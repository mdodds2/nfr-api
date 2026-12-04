package org.dodds.nfrapi.authentication;

import org.dodds.nfrapi.common.BadRequestException;

public class InvalidResetTokenException extends BadRequestException {
    public InvalidResetTokenException() {
        super("Something went wrong. Password Reset has failed");
    }
}
