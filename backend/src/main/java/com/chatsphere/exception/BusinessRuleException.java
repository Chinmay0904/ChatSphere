package com.chatsphere.exception;

import org.springframework.http.HttpStatus;

/** 422 — well-formed request that violates a domain rule (e.g. last group owner). */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String detail) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "business-rule-violation",
                "Business rule violation", detail);
    }
}
