package org.dodds.nfrapi.common;

public abstract class NotFoundException extends RuntimeException {
    protected NotFoundException(String message) { super(message); }
}
