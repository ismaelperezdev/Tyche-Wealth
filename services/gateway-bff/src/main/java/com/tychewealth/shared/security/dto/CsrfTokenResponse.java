package com.tychewealth.shared.security.dto;

/** Token and request header name used by the browser for CSRF protection. */
public record CsrfTokenResponse(String token, String headerName) {}
