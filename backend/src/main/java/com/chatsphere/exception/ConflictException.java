package com.chatsphere.exception;

import org.springframework.http.HttpStatus;

/**
 * 409 — duplicate username/email. The optional field lets the client attach the message to the
 * offending input instead of the form root.
 */
public class ConflictException extends ApiException {

    private final String field;

    public ConflictException(String detail) {
        this(null, detail);
    }

    public ConflictException(String field, String detail) {
        super(HttpStatus.CONFLICT, "conflict", "Conflict", detail);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
