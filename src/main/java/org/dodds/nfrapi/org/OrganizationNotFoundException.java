package org.dodds.nfrapi.org;

import org.dodds.nfrapi.common.NotFoundException;

public class OrganizationNotFoundException extends NotFoundException {
    public OrganizationNotFoundException() {
        super("Organization not found.");
    }
}
