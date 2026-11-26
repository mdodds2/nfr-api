package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.authentication.JwtService;
import org.dodds.nfrapi.org.OrgRole;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(InvitationController.class)
@AutoConfigureMockMvc(addFilters = false)   // skip JWT/security filters for now
public class InvitationControllerTest {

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

}
