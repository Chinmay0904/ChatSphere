package com.chatsphere.exception;

import org.springframework.http.HttpStatus;

/** 401 — wrong password or unknown account. Deliberately identical for both. */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "invalid-credentials", "Invalid credentials",
                "The email/username or password is incorrect.");
    }
}
