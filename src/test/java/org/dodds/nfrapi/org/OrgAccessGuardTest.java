package org.dodds.nfrapi.org;

import org.dodds.nfrapi.authentication.UserPrincipal;
import org.dodds.nfrapi.users.Role;
import org.dodds.nfrapi.users.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
    void shouldAuthorizePlatformAdmin() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.ADMIN);

        when(orgRepository.existsById(orgId)).thenReturn(true);

        var result = orgAccessGuard.isAdmin(orgId, authentication);
        assertThat(result).isTrue();
        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldAuthorizeOrgAdmin() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.USER);
        var membership = OrgMembership.builder()
                .id(UUID.randomUUID())
                .orgRole(OrgRole.ORG_ADMIN)
                .organization(Organization.builder().id(orgId).build())
                .user(User.builder().id(userId).build())
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.of(membership));

        var result = orgAccessGuard.isAdmin(orgId, authentication);

        assertThat(result).isTrue();
    }

    @Test
    void shouldNotAuthorizeMemberAsAdmin() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.USER);
        var membership = OrgMembership.builder()
                .id(UUID.randomUUID())
                .orgRole(OrgRole.MEMBER)
                .organization(Organization.builder().id(orgId).build())
                .user(User.builder().id(userId).build())
                .build();

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.of(membership));

        var result = orgAccessGuard.isAdmin(orgId, authentication);

        assertThat(result).isFalse();
    }

    @Test
    void shouldNotAuthorizeNonMemberAsAdmin() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.USER);

        when(membershipRepository.findByOrganizationIdAndUserId(orgId, userId)).thenReturn(Optional.empty());

        var result = orgAccessGuard.isAdmin(orgId, authentication);

        assertThat(result).isFalse();
    }

    @Test
    void shouldAuthorizeMember() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.USER);

        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, userId)).thenReturn(true);

        var result = orgAccessGuard.isMember(orgId, authentication);

        assertThat(result).isTrue();
    }

    @Test
    void shouldAuthorizePlatformAdminAsMember() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.ADMIN);

        when(orgRepository.existsById(orgId)).thenReturn(true);

        var result = orgAccessGuard.isMember(orgId, authentication);

        assertThat(result).isTrue();
        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldNotAuthorizeAdminMissingOrg() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.ADMIN);

        when(orgRepository.existsById(orgId)).thenReturn(false);

        var result = orgAccessGuard.isAdmin(orgId, authentication);

        assertThat(result).isFalse();
        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldNotAuthorizeNonMember() {
        var orgId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var authentication = auth(userId, "ROLE_" + Role.USER);

        when(membershipRepository.existsByOrganizationIdAndUserId(orgId, userId)).thenReturn(false);

        var result = orgAccessGuard.isMember(orgId, authentication);

        assertThat(result).isFalse();
    }

    private Authentication auth(UUID userId, String role) {
        var principal = new UserPrincipal(userId, "test.user@domain.com");
        return new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority(role)));
    }

}
