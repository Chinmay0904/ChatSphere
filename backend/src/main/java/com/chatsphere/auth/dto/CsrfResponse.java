package com.chatsphere.auth.dto;

/** Lets the SPA read the CSRF header name and token without parsing cookies itself. */
public record CsrfResponse(String headerName, String parameterName, String token) {
}
