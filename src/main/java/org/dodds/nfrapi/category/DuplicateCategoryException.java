package org.dodds.nfrapi.category;

import org.dodds.nfrapi.common.ConflictException;

public class DuplicateCategoryException extends ConflictException {
    public DuplicateCategoryException() {
        super("Category already exists");
    }
}
