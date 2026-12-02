package com.chatsphere.exception;

import org.springframework.http.HttpStatus;

/** Base for domain failures rendered as RFC 7807 ProblemDetail. */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String problemType;
    private final String title;

    protected ApiException(HttpStatus status, String problemType, String title, String detail) {
        super(detail);
        this.status = status;
        this.problemType = problemType;
        this.title = title;
    }

    public HttpStatus status() {
        return status;
    }

    public String problemType() {
        return problemType;
    }

    public String title() {
        return title;
    }
}
