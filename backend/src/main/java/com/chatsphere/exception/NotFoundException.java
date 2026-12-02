package com.chatsphere.exception;

import org.springframework.http.HttpStatus;

/** 404 — resource absent or invisible to the caller (no enumeration leaks). */
public class NotFoundException extends ApiException {

    public NotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, "not-found", "Resource not found", detail);
    }

    public static NotFoundException forResource(String resource, Object id) {
        return new NotFoundException(resource + " '" + id + "' does not exist.");
    }
}
