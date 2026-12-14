package org.dodds.nfrapi.org;

import lombok.RequiredArgsConstructor;
import org.dodds.nfrapi.authentication.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OrgAccessGuard {

    private final OrgRepository orgRepository;
    private final OrgMembershipRepository membershipRepository;

    public boolean isMember(UUID orgId, Authentication auth) {
        if (isSystemAdmin(auth)) return orgRepository.existsById(orgId);
        return membershipRepository.existsByOrganizationIdAndUserId(orgId, callerId(auth));
    }

    public boolean isAdmin(UUID orgId, Authentication auth) {
        if (isSystemAdmin(auth)) return orgRepository.existsById(orgId);
        return membershipRepository.findByOrganizationIdAndUserId(orgId, callerId(auth))
                .map(m -> m.getOrgRole() == OrgRole.ORG_ADMIN)
                .orElse(false);
    }

    private boolean isSystemAdmin(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }

    private UUID callerId(Authentication auth) {
        return ((UserPrincipal) auth.getPrincipal()).userId();
    }
}
