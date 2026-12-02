package com.chatsphere.exception;

import org.springframework.http.HttpStatus;

/** 403 — authenticated caller lacks the group role required for this operation. */
public class ForbiddenException extends ApiException {

    public ForbiddenException(String detail) {
        super(HttpStatus.FORBIDDEN, "group-permission-denied", "Group permission denied", detail);
    }
}
