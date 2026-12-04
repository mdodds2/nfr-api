package org.dodds.nfrapi.category;

import org.dodds.nfrapi.common.ConflictException;

public class DuplicateSubCategoryException extends ConflictException {
    public DuplicateSubCategoryException() {
        super("SubCategory already exists");
    }
}
