package org.dodds.nfrapi.org;

import org.dodds.nfrapi.users.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class OrgAccessGuardTest {

    @Mock
    OrgRepository orgRepository;

    @Mock
    OrgMembershipRepository membershipRepository;

    @InjectMocks
    OrgAccessGuard orgAccessGuard;


    @Test
    void testRequireOrgAccessAsAdmin() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();

        when(orgRepository.existsById(orgId)).thenReturn(true);
        assertDoesNotThrow(() -> orgAccessGuard.requireOrgAccess(orgId, userId, true));
    }

    @Test
    void testRequireOrgAccessAsAdminOrgNotFound() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();

        when(orgRepository.existsById(orgId)).thenReturn(false);
        assertThrows(OrganizationNotFoundException.class, () -> orgAccessGuard.requireOrgAccess(orgId, userId, true));
    }

    @Test
    void testNotAdminNotAMember() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.empty());
        assertThrows(OrganizationNotFoundException.class, () -> orgAccessGuard.requireOrgAccess(orgId, userId, false));
        verify(orgRepository, never()).existsById(any());
    }

    @Test
    void testNotAdminWithMemberRole() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var member = OrgMembership.builder()
                .id(UUID.randomUUID())
                .organization(Organization.builder().id(orgId).build())
                .user(User.builder().id(userId).build())
                .orgRole(OrgRole.MEMBER)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.of(member));
        assertThrows(AccessDeniedException.class, () -> orgAccessGuard.requireOrgAccess(orgId, userId, false));
    }

    @Test
    void testNotAdminWithAdminRole() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var member = OrgMembership.builder()
                .id(UUID.randomUUID())
                .organization(Organization.builder().id(orgId).build())
                .user(User.builder().id(userId).build())
                .orgRole(OrgRole.ORG_ADMIN)
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.of(member));
        assertDoesNotThrow(() -> orgAccessGuard.requireOrgAccess(orgId, userId, false));
    }

}
