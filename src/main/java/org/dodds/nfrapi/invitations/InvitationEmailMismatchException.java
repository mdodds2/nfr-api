package org.dodds.nfrapi.invitations;

public class InvitationEmailMismatchException extends RuntimeException {
    public InvitationEmailMismatchException() {
        super("Invitation email does not match current user email.");
    }
}
