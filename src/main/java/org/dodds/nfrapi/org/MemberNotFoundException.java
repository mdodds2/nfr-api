package org.dodds.nfrapi.org;

import org.dodds.nfrapi.common.NotFoundException;

public class MemberNotFoundException extends NotFoundException {
    public MemberNotFoundException() {
        super("Organization member not found.");
    }
}
