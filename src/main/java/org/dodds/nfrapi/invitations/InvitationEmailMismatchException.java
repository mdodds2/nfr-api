package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.common.ForbiddenException;

public class InvitationEmailMismatchException extends ForbiddenException {
    public InvitationEmailMismatchException() {
        super("Invitation email does not match current user email.");
    }
}
