package org.dodds.nfrapi.org;

import org.dodds.nfrapi.common.ConflictException;

public class UserExistsInOrganizationException extends ConflictException {
    public UserExistsInOrganizationException() {
        super("User already part of organization.");
    }
}
