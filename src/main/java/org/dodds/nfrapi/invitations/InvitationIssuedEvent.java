package org.dodds.nfrapi.invitations;

import java.util.UUID;

public record InvitationIssuedEvent(String email, UUID orgId, String rawToken) {}