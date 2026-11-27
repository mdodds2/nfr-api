package org.dodds.nfrapi.invitations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc   // filters ON
class InvitationSecurityTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void previewShouldBePublic() throws Exception {
        mockMvc.perform(get("/invitations").param("token", "bogus"))
                .andExpect(status().isNotFound());   // got past security, service said 404
    }

    @Test
    void registerShouldBePublic() throws Exception {
        mockMvc.perform(post("/invitations/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest()); // got past security, validation said 400
    }

    @Test
    void acceptShouldRequireAuthentication() throws Exception {
        mockMvc.perform(post("/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"bogus\"}"))
                .andExpect(status().isUnauthorized());
    }
}
