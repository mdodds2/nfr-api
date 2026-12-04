package org.dodds.nfrapi.category;

import org.dodds.nfrapi.common.NotFoundException;

public class CategoryNotFoundException extends NotFoundException {
    public CategoryNotFoundException() {
        super("Category not found.");
    }
}
