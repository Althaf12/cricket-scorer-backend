package com.eternivity.cricketscorer.scoring;

/** The requested action is not possible under the laws or the match's playing conditions. */
public class RuleViolationException extends RuntimeException {
    public RuleViolationException(String message) {
        super(message);
    }
}
