package org.dodds.nfrapi.invitations;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.dodds.nfrapi.authentication.JwtService;
import org.dodds.nfrapi.authentication.UserPrincipal;
import org.dodds.nfrapi.org.OrgRole;
import org.dodds.nfrapi.users.DuplicateUserException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(InvitationController.class)
@AutoConfigureMockMvc(addFilters = false)   // skip JWT/security filters for now
public class InvitationControllerTest {

    private String token;
    private UUID userId;
    private String userEmail;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    InvitationService invitationService;

    @MockitoBean
    JwtService jwtService;   // JwtAuthenticationFilter is a @Component and needs it

    @BeforeEach
    void setup() {
        token = "TOKEN";
        userId = UUID.randomUUID();
        userEmail = "test.user@domain.com";
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnAnInvitationPreview() throws Exception {
        var previewDto = new InvitationPreviewDto(
                "Test Organization",
                "test.user@domain.com",
                OrgRole.MEMBER,
                "sender@domain.com",
                false);

        when(invitationService.previewInvitation(token)).thenReturn(previewDto);

        mockMvc.perform(get("/invitations").param("token", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orgName").value(previewDto.orgName()))
                .andExpect(jsonPath("$.email").value(previewDto.email()))
                .andExpect(jsonPath("$.orgRole").value(previewDto.orgRole().name()))
                .andExpect(jsonPath("$.senderEmail").value(previewDto.senderEmail()))
                .andExpect(jsonPath("$.existingUser").value(false));
    }

    @Test
    void shouldNotReturnAnInvitationPreviewInvitationNotFound() throws Exception {
        when(invitationService.previewInvitation(token)).thenThrow(new InvitationNotFoundException());

        mockMvc.perform(get("/invitations").param("token", token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Invitation not found."));
    }

    @Test
    void shouldRegisterFromInvitation() throws Exception {
        var request = RegisterInvitationRequest.builder()
                .token("TOKEN")
                .name("Test User")
                .password("super_secret")
                .build();

        mockMvc.perform(post("/invitations/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        verify(invitationService).registerFromInvitation(request);
    }

    @Test
    void shouldNotRegisterFromInvitationBlankName() throws Exception {
        var request = RegisterInvitationRequest.builder()
                .token("TOKEN")
                .name("")
                .password("super_secret")
                .build();

        mockMvc.perform(post("/invitations/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(invitationService, never()).registerFromInvitation(any());
    }

    @Test
    void shouldNotRegisterFromInvitationShortPassword() throws Exception {
        var request = RegisterInvitationRequest.builder()
                .token("TOKEN")
                .name("Test User")
                .password("s")
                .build();

        mockMvc.perform(post("/invitations/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(invitationService, never()).registerFromInvitation(any());
    }

    @Test
    void shouldNotRegisterFromInvitationDuplicateUser() throws Exception {
        var request = RegisterInvitationRequest.builder()
                .token("TOKEN")
                .name("Test User")
                .password("super_secret")
                .build();

        doThrow(new DuplicateUserException()).when(invitationService).registerFromInvitation(request);

        mockMvc.perform(post("/invitations/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldAcceptInvitation() throws Exception {
        var request = AcceptInvitationRequest.builder()
                .token(token)
                .build();

        SecurityContextHolder.getContext().setAuthentication(getTestAuthToken(userId, userEmail, "USER"));

        mockMvc.perform(post("/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNoContent());

        verify(invitationService).acceptInvitation(token, userId, userEmail);
    }

    @Test
    void shouldNotAcceptInvitationEmailMismatch() throws Exception {
        var request = AcceptInvitationRequest.builder()
                .token(token)
                .build();

        doThrow(new InvitationEmailMismatchException()).when(invitationService).acceptInvitation(token, userId, userEmail);

        SecurityContextHolder.getContext().setAuthentication(getTestAuthToken(userId, userEmail, "USER"));

        mockMvc.perform(post("/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Invitation email does not match current user email."));
    }

    @Test
    void shouldNotAcceptInvitationExpiredToken() throws Exception {
        var request = AcceptInvitationRequest.builder()
                .token(token)
                .build();

        doThrow(new InvitationNotFoundException()).when(invitationService).acceptInvitation(token, userId, userEmail);

        SecurityContextHolder.getContext().setAuthentication(getTestAuthToken(userId, userEmail, "USER"));

        mockMvc.perform(post("/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Invitation not found."));
    }

    @Test
    void shouldNotAcceptInvitationEmptyToken() throws Exception {
        var request = AcceptInvitationRequest.builder()
                .token("")
                .build();

        SecurityContextHolder.getContext().setAuthentication(getTestAuthToken(userId, userEmail, "USER"));

        mockMvc.perform(post("/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());

        verify(invitationService, never()).acceptInvitation(any(), any(), any());
    }

    private UsernamePasswordAuthenticationToken getTestAuthToken(UUID userId, String email, String role) {
        return new UsernamePasswordAuthenticationToken(
                new UserPrincipal(userId, email),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))
        );
    }

}
