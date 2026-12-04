package org.dodds.nfrapi.users;

import org.dodds.nfrapi.common.ConflictException;

public class DuplicateUserException extends ConflictException {
    public DuplicateUserException() {
        super("User already exists.");
    }
}
