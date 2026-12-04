package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.common.NotFoundException;

public class InvitationNotFoundException extends NotFoundException {
    public InvitationNotFoundException() {
        super("Invitation not found.");
    }
}
