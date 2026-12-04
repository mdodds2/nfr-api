package org.dodds.nfrapi.common;

public abstract class ConflictException extends RuntimeException {
    protected ConflictException(String message) { super(message); }
}
