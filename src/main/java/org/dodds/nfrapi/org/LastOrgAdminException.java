package org.dodds.nfrapi.org;

import org.dodds.nfrapi.common.ConflictException;

public class LastOrgAdminException extends ConflictException {
    public LastOrgAdminException() {
        super("An organization needs at least one org admin");
    }
}
