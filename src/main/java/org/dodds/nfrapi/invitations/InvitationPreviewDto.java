package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.org.OrgRole;

public record InvitationPreviewDto(String orgName, String email, OrgRole orgRole, String senderEmail, boolean existingUser) {
}
