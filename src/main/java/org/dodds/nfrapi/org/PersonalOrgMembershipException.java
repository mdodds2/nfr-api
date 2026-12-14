package org.dodds.nfrapi.org;

import org.dodds.nfrapi.common.ConflictException;

public class PersonalOrgMembershipException extends ConflictException {
    public PersonalOrgMembershipException() {
        super("Members cannot be added to a personal organization");
    }
}
