package org.dodds.nfrapi.invitations;

public class InvitationNotPendingException extends RuntimeException {
    public InvitationNotPendingException() {
        super("Invitation not in PENDING status.");
    }
}
