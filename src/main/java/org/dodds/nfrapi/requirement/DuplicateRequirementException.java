package org.dodds.nfrapi.requirement;

import org.dodds.nfrapi.common.ConflictException;

public class DuplicateRequirementException extends ConflictException {
    public DuplicateRequirementException() {
        super("A requirement with the same identifier already exists");
    }
}
