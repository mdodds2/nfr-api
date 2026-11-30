package org.dodds.nfrapi.org;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OrgAccessGuard {

    private final OrgRepository orgRepository;
    private final OrgMembershipRepository membershipRepository;

    public void requireOrgAccess(UUID orgId, UUID callerId, boolean isAdmin) {
        if (isAdmin) {
            if (!orgRepository.existsById(orgId)) throw new OrganizationNotFoundException();
            return;
        }
        requireOrgAdmin(orgId, callerId);
    }

    public void requireOrgAdmin(UUID orgId, UUID userId) {
        var membership = membershipRepository.findByOrganizationIdAndUserId(orgId, userId).orElseThrow(OrganizationNotFoundException::new);
        if (membership.getOrgRole() != OrgRole.ORG_ADMIN) {
            throw new AccessDeniedException("Current user is not an ORG_ADMIN");
        }
    }

}
