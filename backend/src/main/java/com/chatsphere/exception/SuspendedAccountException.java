package com.chatsphere.exception;

import org.springframework.http.HttpStatus;

/** 403 — credentials are valid but the account may not sign in. */
public class SuspendedAccountException extends ApiException {

    public SuspendedAccountException() {
        super(HttpStatus.FORBIDDEN, "account-suspended", "Account suspended",
                "This account is suspended and cannot sign in. Contact support if you believe "
                        + "this is a mistake.");
    }
}
