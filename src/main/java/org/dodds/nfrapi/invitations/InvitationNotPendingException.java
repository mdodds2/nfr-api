package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.common.ConflictException;

public class InvitationNotPendingException extends ConflictException {
    public InvitationNotPendingException() {
        super("Invitation not in PENDING status.");
    }
}
