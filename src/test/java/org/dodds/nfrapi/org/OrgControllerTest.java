package org.dodds.nfrapi.org;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.dodds.nfrapi.authentication.JwtService;
import org.dodds.nfrapi.authentication.UserPrincipal;
import org.dodds.nfrapi.invitations.*;
import org.dodds.nfrapi.users.Role;
import org.dodds.nfrapi.users.UserNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OrgController.class)
@AutoConfigureMockMvc(addFilters = false)   // skip JWT/security filters for now
@Import(OrgControllerTest.MethodSecurityConfig.class)
public class OrgControllerTest {

    @TestConfiguration
    @EnableMethodSecurity
    static class MethodSecurityConfig { }

    private UUID userId;
    private String userEmail;

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockitoBean
    OrgService orgService;

    @MockitoBean
    InvitationService invitationService;

    @MockitoBean(name = "orgAccessGuard")
    OrgAccessGuard orgAccessGuard;   // @MockBean if you're on Boot

    @MockitoBean
    JwtService jwtService;   // JwtAuthenticationFilter is a @Component and needs it

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        userEmail = "test.user@domain.com";
        loginAs(Role.USER);
        when(orgAccessGuard.isMember(any(), any())).thenReturn(true);
        when(orgAccessGuard.isAdmin(any(), any())).thenReturn(true);
    }
    
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnAnOrgAndReadThePrincipal() throws Exception {
        var orgId = UUID.randomUUID();
        var org = OrgDto.builder().id(orgId).name("Org 1").slug("org-1").build();

        when(orgService.getOrganization(orgId)).thenReturn(org);

        mockMvc.perform(get("/organizations/{id}", orgId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(org.getId().toString()))
                .andExpect(jsonPath("$.name").value(org.getName()))
                .andExpect(jsonPath("$.slug").value(org.getSlug()));
    }

    @Test
    void shouldReturn404WhenOrgNotFound() throws Exception {
        var orgId = UUID.randomUUID();
        when(orgService.getOrganization(orgId)).thenThrow(new OrganizationNotFoundException());

        mockMvc.perform(get("/organizations/{id}", orgId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Organization not found."));
    }

    @Test
    void shouldGetAllOrgsForUser() throws Exception {
        var orgId = UUID.randomUUID();
        var orgDto = OrgDto.builder().id(orgId).name("Org 1").slug("org-1").build();

        when(orgService.getAllOrganizations(userId, false,"slug")).thenReturn(List.of(orgDto));

        mockMvc.perform(get("/organizations").param("sort", "slug"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(orgDto.getId().toString()))
                .andExpect(jsonPath("$[0].name").value(orgDto.getName()))
                .andExpect(jsonPath("$[0].slug").value(orgDto.getSlug()))
        ;
    }

    @Test
    void shouldGetAllOrgsForUserJustSortedDifferently() throws Exception {
        var orgId = UUID.randomUUID();
        var orgDto = OrgDto.builder().id(orgId).name("Org 1").slug("org-1").build();

        when(orgService.getAllOrganizations(userId, false,"name")).thenReturn(List.of(orgDto));

        mockMvc.perform(get("/organizations").param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(orgDto.getId().toString()))
                .andExpect(jsonPath("$[0].name").value(orgDto.getName()))
                .andExpect(jsonPath("$[0].slug").value(orgDto.getSlug()));
    }

    @Test
    void shouldGetAllOrgsForPlatformAdmin() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var orgDto = OrgDto.builder().id(orgId).name("Org 1").slug("org-1").build();

        when(orgService.getAllOrganizations(userId, true,"name")).thenReturn(List.of(orgDto));

        mockMvc.perform(get("/organizations").param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(orgDto.getId().toString()))
                .andExpect(jsonPath("$[0].name").value(orgDto.getName()))
                .andExpect(jsonPath("$[0].slug").value(orgDto.getSlug()));
    }

    @Test
    void shouldGetAllOrgMembers() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var memberDto = OrgMemberDto.builder()
                .userId(userId)
                .orgRole(OrgRole.ORG_ADMIN)
                .name("Test User")
                .email("test.user@domain.com")
                .build();

        when(orgService.getMembersForOrganization(orgId, "name")).thenReturn(List.of(memberDto));

        mockMvc.perform(get("/organizations/{id}/members", orgId).param("sort", "name"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(memberDto.getUserId().toString()))
                .andExpect(jsonPath("$[0].name").value(memberDto.getName()))
                .andExpect(jsonPath("$[0].email").value(memberDto.getEmail()));
    }

    @Test
    void shouldNotGetAllOrgMembersOrgForbidden() throws Exception {
        var orgId = UUID.randomUUID();

        when(orgAccessGuard.isMember(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(get("/organizations/{id}/members", orgId).param("sort", "name"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orgService);
    }

    @Test
    void shouldNotGetAllOrgMembersOrgNotFound() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();

        when(orgService.getMembersForOrganization(orgId, "name")).thenThrow(new OrganizationNotFoundException());

        mockMvc.perform(get("/organizations/{id}/members", orgId).param("sort", "name"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldAddAnExistingUserToAnOrgAsPlatformAdmin() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();

        var memberDto = OrgMemberDto.builder()
                .userId(userId)
                .orgRole(OrgRole.MEMBER)
                .name("Test User")
                .email("test.user@domain.com")
                .build();

        var request = AddMemberToOrgRequest.builder()
                        .email("test.user@domain.com")
                        .orgRole(OrgRole.MEMBER)
                        .build();

        var addMemberResult = AddMemberResult.builder()
                .status(AddMemberResult.ResponseStatus.ADDED)
                .email("test.user@domain.com")
                .member(memberDto)
                .build();

        when(orgService.addMemberToOrganizationByEmail(orgId, userEmail,request)).thenReturn(addMemberResult);

        mockMvc.perform(post("/organizations/{id}/members", orgId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(addMemberResult.getStatus().toString()))
                .andExpect(jsonPath("$.member.userId").value(memberDto.getUserId().toString()))
                .andExpect(jsonPath("$.member.name").value(memberDto.getName()))
                .andExpect(jsonPath("$.member.email").value(memberDto.getEmail()));
    }

    @Test
    void shouldAddAnExistingUserToAnOrgAsOrgAdmin() throws Exception {
        var orgId = UUID.randomUUID();

        var memberDto = OrgMemberDto.builder()
                .userId(userId)
                .orgRole(OrgRole.ORG_ADMIN)
                .name("Test User")
                .email("test.user@domain.com")
                .build();

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        var addMemberResult = AddMemberResult.builder()
                .status(AddMemberResult.ResponseStatus.ADDED)
                .email("test.user@domain.com")
                .member(memberDto)
                .build();

        when(orgService.addMemberToOrganizationByEmail(orgId, userEmail, request)).thenReturn(addMemberResult);

        mockMvc.perform(post("/organizations/{id}/members", orgId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(addMemberResult.getStatus().toString()))
                .andExpect(jsonPath("$.member.userId").value(memberDto.getUserId().toString()))
                .andExpect(jsonPath("$.member.name").value(memberDto.getName()))
                .andExpect(jsonPath("$.member.email").value(memberDto.getEmail()));
    }

    @Test
    void shouldNotAddAnExistingUserToAnOrgUserNotFound() throws Exception {
        var orgId = UUID.randomUUID();

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(orgService.addMemberToOrganizationByEmail(orgId, userEmail, request)).thenThrow(new UserNotFoundException());

        mockMvc.perform(post("/organizations/{id}/members", orgId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotAddAnExistingUserToAnOrgExistingUser() throws Exception {
        var orgId = UUID.randomUUID();

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(orgService.addMemberToOrganizationByEmail(orgId, userEmail, request)).thenThrow(new UserExistsInOrganizationException());

        mockMvc.perform(post("/organizations/{id}/members", orgId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldNotAddAnExistingUserToAnOrgForbidden() throws Exception {
        var orgId = UUID.randomUUID();

        var request = AddMemberToOrgRequest.builder()
                .email("test.user@domain.com")
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(orgAccessGuard.isAdmin(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(post("/organizations/{id}/members", orgId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(orgService);
    }

    @Test
    void shouldNotAddAnExistingUserToAnOrgInvalidRequest() throws Exception {
        var orgId = UUID.randomUUID();

        var request = AddMemberToOrgRequest.builder()
                .email(null)
                .orgRole(null)
                .build();

        mockMvc.perform(post("/organizations/{id}/members", orgId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(orgService);
    }

    @Test
    void shouldUpdateAMemberRole() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder().orgRole(OrgRole.ORG_ADMIN).build();
        var memberDto = OrgMemberDto.builder()
                .userId(targetUserId)
                .orgRole(OrgRole.ORG_ADMIN)
                .name("Test User")
                .email("test.user@domain.com")
                .build();

        when(orgService.updateMemberRole(eq(orgId), eq(targetUserId), any(UpdateMemberRoleRequest.class))).thenReturn(memberDto);
        mockMvc.perform(patch("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(memberDto.getUserId().toString()))
                .andExpect(jsonPath("$.name").value(memberDto.getName()))
                .andExpect(jsonPath("$.email").value(memberDto.getEmail()))
                .andExpect(jsonPath("$.orgRole").value(memberDto.getOrgRole().toString()));
    }

    @Test
    void shouldUpdateAMemberRoleOrgAdmin() throws Exception {
        loginAs(Role.USER);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder().orgRole(OrgRole.ORG_ADMIN).build();
        var memberDto = OrgMemberDto.builder()
                .userId(targetUserId)
                .orgRole(OrgRole.ORG_ADMIN)
                .name("Test User")
                .email("test.user@domain.com")
                .build();

        when(orgService.updateMemberRole(eq(orgId), eq(targetUserId), any(UpdateMemberRoleRequest.class))).thenReturn(memberDto);
        mockMvc.perform(patch("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(memberDto.getUserId().toString()))
                .andExpect(jsonPath("$.name").value(memberDto.getName()))
                .andExpect(jsonPath("$.email").value(memberDto.getEmail()))
                .andExpect(jsonPath("$.orgRole").value(memberDto.getOrgRole().toString()));
    }

    @Test
    void shouldNotUpdateAMemberRoleOrgNotFound() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder().orgRole(OrgRole.ORG_ADMIN).build();

        when(orgService.updateMemberRole(eq(orgId), eq(targetUserId), any(UpdateMemberRoleRequest.class))).thenThrow(new OrganizationNotFoundException());
        mockMvc.perform(patch("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotUpdateAMemberRoleMemberNotFound() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder().orgRole(OrgRole.ORG_ADMIN).build();

        when(orgService.updateMemberRole(eq(orgId), eq(targetUserId), any(UpdateMemberRoleRequest.class))).thenThrow(new MemberNotFoundException());
        mockMvc.perform(patch("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotUpdateAMemberRoleLastOrgAdmin() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        var request = UpdateMemberRoleRequest.builder().orgRole(OrgRole.ORG_ADMIN).build();

        when(orgService.updateMemberRole(eq(orgId), eq(targetUserId), any(UpdateMemberRoleRequest.class))).thenThrow(new LastOrgAdminException());

        mockMvc.perform(patch("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }


    @Test
    void shouldRemoveMemberFromOrg() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        mockMvc.perform(delete("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId))
                        .andExpect(status().isNoContent());

        verify(orgService).removeMember(orgId, targetUserId);
    }

    @Test
    void shouldNotRemoveMemberFromOrgLastAdmin() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        doThrow(LastOrgAdminException.class)
                .when(orgService)
                .removeMember(orgId, targetUserId);

        mockMvc.perform(delete("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldNotRemoveMemberNotFound() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        doThrow(MemberNotFoundException.class)
                .when(orgService)
                .removeMember(orgId, targetUserId);

        mockMvc.perform(delete("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotRemoveMemberOrgNotFound() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        doThrow(OrganizationNotFoundException.class)
                .when(orgService)
                .removeMember(orgId, targetUserId);

        mockMvc.perform(delete("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotRemoveMemberAccessDenied() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var targetUserId = UUID.randomUUID();

        when(orgAccessGuard.isAdmin(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(delete("/organizations/{orgId}/members/{targetUserId}", orgId, targetUserId))
                .andExpect(status().isForbidden());
        verify(orgAccessGuard).isAdmin(any(), any());
    }

    @Test
    void shouldReturnAListOfInvitationsForOrg() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();

        var dto = InvitationDto.builder().id(UUID.randomUUID()).orgId(orgId).email("invitee@domain.com").build();
        when(invitationService.getInvitationsForOrganization(orgId, InvitationStatus.PENDING)).thenReturn(List.of(dto));

        mockMvc.perform(get("/organizations/{orgId}/invitations", orgId).param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("invitee@domain.com"))
                .andExpect(jsonPath("$[0].tokenHash").doesNotExist());
    }

    @Test
    void shouldReturnAListOfInvitationsForOrgDefault() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();

        var dto = InvitationDto.builder().id(UUID.randomUUID()).orgId(orgId).email("invitee@domain.com").build();
        when(invitationService.getInvitationsForOrganization(orgId, InvitationStatus.PENDING)).thenReturn(List.of(dto));

        mockMvc.perform(get("/organizations/{orgId}/invitations", orgId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("invitee@domain.com"))
                .andExpect(jsonPath("$[0].tokenHash").doesNotExist());
    }

    @Test
    void shouldNotReturnAListOfInvitationsForOrgBadStatus() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();

        mockMvc.perform(get("/organizations/{orgId}/invitations", orgId).param("status", "BOGUS"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(invitationService);
    }

    @Test
    void shouldRevokeInvitation() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        mockMvc.perform(delete("/organizations/{orgId}/invitations/{inviteId}", orgId, inviteId))
                .andExpect(status().isNoContent());

        verify(invitationService).revokeInvitation(inviteId, orgId);
    }

    @Test
    void shouldNotRevokeInvitationNotFound() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        doThrow(InvitationNotFoundException.class).when(invitationService).revokeInvitation(inviteId, orgId);

        mockMvc.perform(delete("/organizations/{orgId}/invitations/{inviteId}", orgId, inviteId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotRevokeInvitationForbidden() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        when(orgAccessGuard.isAdmin(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(delete("/organizations/{orgId}/invitations/{inviteId}", orgId, inviteId))
                .andExpect(status().isForbidden());
        verifyNoInteractions(invitationService);
    }

    @Test
    void shouldNotRevokeInvitationBadRequest() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();

        mockMvc.perform(delete("/organizations/{orgId}/invitations/{inviteId}", orgId, "not-a-uuid"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(invitationService);
    }

    @Test
    void shouldNotRevokeInvitationNotPending() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        doThrow(InvitationNotPendingException.class).when(invitationService).revokeInvitation(inviteId, orgId);

        mockMvc.perform(delete("/organizations/{orgId}/invitations/{inviteId}", orgId, inviteId))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldResendAnInvite() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        var dto = InvitationDto.builder().id(inviteId).orgId(orgId).email("test.user@domain.com").status(InvitationStatus.PENDING).build();
        when(invitationService.resendInvitation(inviteId, orgId)).thenReturn(dto);

        mockMvc.perform(post("/organizations/{orgId}/invitations/{inviteId}/resend", orgId, inviteId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(inviteId.toString()))
                .andExpect(jsonPath("$.email").value("test.user@domain.com"))
                .andExpect(jsonPath("$.tokenHash").doesNotExist());

        verify(invitationService).resendInvitation(inviteId, orgId);
    }

    @Test
    void shouldNotResendAnInviteNotFound() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        doThrow(InvitationNotFoundException.class).when(invitationService).resendInvitation(inviteId, orgId);

        mockMvc.perform(post("/organizations/{orgId}/invitations/{inviteId}/resend", orgId, inviteId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldNotResendAnInviteNotPending() throws Exception {
        loginAs(Role.ADMIN);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        doThrow(InvitationNotPendingException.class).when(invitationService).resendInvitation(inviteId, orgId);

        mockMvc.perform(post("/organizations/{orgId}/invitations/{inviteId}/resend", orgId, inviteId))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldNotResendAnInviteForbidden() throws Exception {
        loginAs(Role.USER);
        var orgId = UUID.randomUUID();
        var inviteId = UUID.randomUUID();

        when(orgAccessGuard.isAdmin(eq(orgId), any())).thenReturn(false);

        mockMvc.perform(post("/organizations/{orgId}/invitations/{inviteId}/resend", orgId, inviteId))
                .andExpect(status().isForbidden());
        verifyNoInteractions(invitationService);
    }

    @Test
    void shouldNotResendAnInviteBadRequest() throws Exception {
        loginAs(Role.ADMIN);
        var inviteId = UUID.randomUUID();

        mockMvc.perform(post("/organizations/{orgId}/invitations/{inviteId}/resend", "BAD-ORG-ID-UUID", inviteId))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(invitationService);
    }

    private void loginAs(Role role) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new UserPrincipal(userId, userEmail),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.toString()))
                )
        );
    }

}
