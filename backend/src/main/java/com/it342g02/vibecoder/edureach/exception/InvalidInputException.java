package com.it342g02.vibecoder.edureach.exception;

/** A field value that is not acceptable (for example: a link that is not http or https). Returns 400. */
public class InvalidInputException extends RuntimeException {

    public InvalidInputException(String message) {
        super(message);
    }
}
