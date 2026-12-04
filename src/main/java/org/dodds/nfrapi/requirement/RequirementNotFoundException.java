package org.dodds.nfrapi.requirement;

import org.dodds.nfrapi.common.NotFoundException;

public class RequirementNotFoundException extends NotFoundException {
    public RequirementNotFoundException() {
        super("Requirement not found");
    }
}
