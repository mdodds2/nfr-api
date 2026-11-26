package org.dodds.nfrapi.invitations;

public class InvitationNotFoundException extends RuntimeException {
    public InvitationNotFoundException() {
        super("Invitation not found.");
    }
}
