package org.dodds.nfrapi.common;

public abstract class ForbiddenException extends RuntimeException {
    protected ForbiddenException(String message) { super(message); }
}
