package org.dodds.nfrapi.users;

import org.dodds.nfrapi.common.NotFoundException;

public class UserNotFoundException extends NotFoundException {
    public UserNotFoundException() {
        super("User not found");
    }
}
