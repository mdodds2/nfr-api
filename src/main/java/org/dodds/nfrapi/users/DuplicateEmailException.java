package org.dodds.nfrapi.users;

import org.dodds.nfrapi.common.ConflictException;

public class DuplicateEmailException extends ConflictException {
    public DuplicateEmailException() {
        super("Email already exists.");
    }
}
