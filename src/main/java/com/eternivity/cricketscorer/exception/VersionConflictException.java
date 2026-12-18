package com.eternivity.cricketscorer.exception;

/**
 * Thrown when a scoring mutation carries a stale or out-of-order version.
 * Maps to HTTP 409 Conflict.
 */
public class VersionConflictException extends RuntimeException {
    public VersionConflictException(String message) {
        super(message);
    }
}