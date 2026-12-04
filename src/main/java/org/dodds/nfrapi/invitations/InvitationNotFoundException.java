package org.dodds.nfrapi.invitations;

import org.dodds.nfrapi.common.NotFoundException;
import org.hibernate.annotations.NotFound;

public class InvitationNotFoundException extends NotFoundException {
    public InvitationNotFoundException() {
        super("Invitation not found.");
    }
}
