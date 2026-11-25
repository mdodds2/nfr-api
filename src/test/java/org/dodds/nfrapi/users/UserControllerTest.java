package org.dodds.nfrapi.users;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.dodds.nfrapi.authentication.JwtService;
import org.dodds.nfrapi.authentication.UserPrincipal;
import org.dodds.nfrapi.org.OrgMembershipDto;
import org.dodds.nfrapi.org.OrgRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@Slf4j
@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)   // skip JWT/security filters for now
class UserControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockitoBean
    UserService userService;

    @MockitoBean
    JwtService jwtService;   // JwtAuthenticationFilter is a @Component and needs it

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new UserPrincipal(UUID.randomUUID(), "test.user@domain.com"),
                        null,
                         List.of(new SimpleGrantedAuthority("ROLE_USER"))
                )
        );
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void loginAs(UUID id, String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new UserPrincipal(id, email),
                        null,
                        List.of()
                )
        );
    }
    private void loginAsAdmin(UUID userId, String userEmail) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new UserPrincipal(userId, userEmail),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                )
        );
    }


    @Test
    void shouldGetAllUsersSortedByEmail() throws Exception {

        var user1 = UserDto.builder().id(UUID.randomUUID()).name("Test User1").email("user1@example.com").build();
        var user2 = UserDto.builder().id(UUID.randomUUID()).name("Test User2").email("user2@example.com").build();
        var user3 = UserDto.builder().id(UUID.randomUUID()).name("Test User3").email("user3@example.com").build();

        when(userService.getAllUsers("email")).thenReturn(List.of(user1, user2, user3));

        mockMvc.perform(get("/users").param("sort", "email"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(user1.getId().toString()))
                .andExpect(jsonPath("$[1].id").value(user2.getId().toString()))
                .andExpect(jsonPath("$[2].id").value(user3.getId().toString()));
    }

    @Test
    void shouldGetAUser() throws Exception {
        var id = UUID.randomUUID();
        var userEmail = "test.user@domain.com";
        var userDto = UserDto.builder()
                .id(id)
                .name("Test User1")
                .email("user1@example.com")
                .build();

        when(userService.getUser(any())).thenReturn(userDto);

        loginAsAdmin(id, userEmail);
        mockMvc.perform(get("/users/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void shouldGetCurrentUser() throws Exception {
        var userId = UUID.randomUUID();
        var org = OrgMembershipDto.builder()
                .id(UUID.randomUUID())
                .name("TEST ORG")
                .slug("test-org")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        List<OrgMembershipDto> orgs = List.of(org);

        var currentUserDto = CurrentUserDto.builder()
                .id(userId)
                .name("Test User1")
                .email("user1@example.com")
                .role(Role.USER)
                .orgs(orgs)
                .build();

        when(userService.getCurrentUser(userId)).thenReturn(currentUserDto);

        loginAs(userId, "test.user@domain.com");
        mockMvc.perform(get("/users/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(userId.toString()))
                .andExpect(jsonPath("$.email").value("user1@example.com"))
                .andExpect(jsonPath("$.orgs[0].name").value("TEST ORG"))
                .andExpect(jsonPath("$.orgs[0].orgRole").value("ORG_ADMIN"));
    }

    @Test
    void shouldNotGetAUserNotFound() throws Exception {
        var id = UUID.randomUUID();

        when(userService.getCurrentUser(id)).thenThrow(new UserNotFoundException());

        loginAs(id, "test.user@domain.com");
        mockMvc.perform(get("/users/me"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("User not found"));
    }

    @Test
    void shouldCreateAUser() throws Exception {
        var userId = UUID.randomUUID();
        var request = RegisterUserRequest.builder().name("Test User").email("user@example.com").password("ENCODED1").build();
        var userDto = UserDto.builder().id(userId).name("Test User").email("user@example.com").build();

        when(userService.registerUser(any())).thenReturn(userDto);

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/users/" + userId)))
                .andExpect(jsonPath("$.id").value(userId.toString()));

        verify(userService).registerUser(request);
    }

    @Test
    void shouldNotCreateAUserDuplicateEmail() throws Exception {
        var request = RegisterUserRequest.builder().name("Test User").email("user@example.com").password("ENCODED1").build();

        when(userService.registerUser(any())).thenThrow(new DuplicateUserException());

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("User already exists."));
    }

    @Test
    void shouldNotCreateAUserMissingCredentials() throws Exception {
        var request = RegisterUserRequest.builder().name("Test User").build();

        mockMvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldUpdateAUser() throws Exception {
        var id = UUID.randomUUID();
        var request = UpdateUserRequest.builder().name("Test User").email("user@example.com").build();
        var userDto = UserDto.builder().id(id).name("Test User").email("user@example.com").build();

        when(userService.updateUser(eq(id), any(UpdateUserRequest.class))).thenReturn(userDto);

        loginAs(id, "test.user@domain.com");
        mockMvc.perform(put("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()));

        verify(userService).updateUser(id, request);
    }

    @Test
    void shouldNotUpdateAUserNotFound() throws Exception {
        var id = UUID.randomUUID();
        var request = UpdateUserRequest.builder().name("Test User").email("user@example.com").build();

        when(userService.updateUser(eq(id), any(UpdateUserRequest.class))).thenThrow(new UserNotFoundException());

        loginAs(id, "test.user@domain.com");
        mockMvc.perform(put("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotUpdateAUserBadRequest() throws Exception {
        var id = UUID.randomUUID();
        var request = UpdateUserRequest.builder().name("Test User").email("not-an-email").build();

        loginAs(id, "test.user@domain.com");
        mockMvc.perform(put("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldNotUpdateAUserNoToken() throws Exception {
        var request = UpdateUserRequest.builder().name("Test User").email("not-an-email").build();

        mockMvc.perform(put("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldNotUpdateAUserDuplicateEmail() throws Exception {
        var request = UpdateUserRequest.builder().name("Test User").email("user@domain.com").build();

        when(userService.updateUser(any(), any())).thenThrow(new DuplicateEmailException());

        mockMvc.perform(put("/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldDeleteAUser() throws Exception {
        var id = UUID.randomUUID();

        doNothing().when(userService).deleteUser(id);

        mockMvc.perform(delete("/users/{id}", id))
                .andExpect(status().isNoContent());

        verify(userService).deleteUser(id);
    }

    @Test
    void shouldNotDeleteAUserNotFound() throws Exception {
        var id = UUID.randomUUID();

        doThrow(new UserNotFoundException()).when(userService).deleteUser(id);

        mockMvc.perform(delete("/users/{id}", id))
                .andExpect(status().isNotFound());

    }

    @Test
    void shouldChangeLoggedInUserPassword() throws Exception {
        var id = UUID.randomUUID();
        loginAs(id, "test.user@domain.com");

        var request = ChangePasswordRequest.builder().oldPassword("OLDPASSWORD").newPassword("NEWPASSWORD").build();

        try {
            mockMvc.perform(post("/users/me/change-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNoContent());
        } finally {
            SecurityContextHolder.clearContext();
        }

        verify(userService).changePassword(eq(id), any());
    }

    @Test
    void shouldNotChangeLoggedInUserNotFound() throws Exception {
        var id = UUID.randomUUID();
        loginAs(id, "test.user@domain.com");

        var request = ChangePasswordRequest.builder().oldPassword("OLDPASSWORD").newPassword("NEWPASSWORD").build();

        doThrow(UserNotFoundException.class).when(userService).changePassword(eq(id), any());

        try {
            mockMvc.perform(post("/users/me/change-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isNotFound());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void shouldNotChangeLoggedInUserForbidden() throws Exception {
        var id = UUID.randomUUID();
        loginAs(id, "test.user@domain.com");

        var request = ChangePasswordRequest.builder().oldPassword("OLDPASSWORD").newPassword("NEWPASSWORD").build();

        doThrow(AccessDeniedException.class).when(userService).changePassword(eq(id), any());

        try {
            mockMvc.perform(post("/users/me/change-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isForbidden());
        } finally {
            SecurityContextHolder.clearContext();
        }

        verify(userService).changePassword(eq(id), any());
    }

    @Test
    void shouldNotChangeLoggedInUserBadRequest() throws Exception {
        var request = ChangePasswordRequest.builder().oldPassword("OLDPASSWORD").newPassword("NEW").build();

        mockMvc.perform(post("/users/me/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

}