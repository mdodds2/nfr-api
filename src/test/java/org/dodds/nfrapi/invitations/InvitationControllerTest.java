package org.dodds.nfrapi.invitations;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.dodds.nfrapi.authentication.JwtService;
import org.dodds.nfrapi.org.OrgRole;
import org.dodds.nfrapi.users.DuplicateUserException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(InvitationController.class)
@AutoConfigureMockMvc(addFilters = false)   // skip JWT/security filters for now
public class InvitationControllerTest {

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    InvitationService invitationService;

    @MockitoBean
    JwtService jwtService;   // JwtAuthenticationFilter is a @Component and needs it

    @Test
    void shouldReturnAnInvitationPreview() throws Exception {
        var token = "TOKEN";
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
        var token = "TOKEN";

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

}
