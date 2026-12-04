package org.dodds.nfrapi.category;

import org.dodds.nfrapi.common.NotFoundException;

public class SubCategoryNotFoundException extends NotFoundException {
    public SubCategoryNotFoundException() {
        super("Subcategory not found.");
    }
}
