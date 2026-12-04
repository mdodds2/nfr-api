package org.dodds.nfrapi.requirement;

import org.dodds.nfrapi.common.ConflictException;

public class RequirementInUseException extends ConflictException {
    public RequirementInUseException() {
        super("Unable to delete.  This Quality Attribute is in use by existing reports");
    }
}
