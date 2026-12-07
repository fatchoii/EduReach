package com.it342g02.vibecoder.edureach.exception;

/** A request that is well formed but not allowed right now (for example: no attempts left). */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
