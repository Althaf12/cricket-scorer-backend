package com.eternivity.cricketscorer.exception;

/**
 * Thrown when a scorer credential or public viewing token is invalid,
 * revoked, or expired. Maps to HTTP 403 Forbidden.
 */
public class AccessDeniedException extends RuntimeException {
    public AccessDeniedException(String message) {
        super(message);
    }
}