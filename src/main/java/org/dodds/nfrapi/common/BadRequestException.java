package org.dodds.nfrapi.common;

public abstract class BadRequestException extends RuntimeException {
    protected BadRequestException(String message) { super(message); }
}
