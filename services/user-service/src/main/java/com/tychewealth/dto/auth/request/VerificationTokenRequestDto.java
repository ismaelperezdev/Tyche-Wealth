package com.tychewealth.dto.auth.request;

import static com.tychewealth.constants.ValidationConstants.MUST_NOT_BE_BLANK;

import jakarta.validation.constraints.NotBlank;

/** Request payload containing a one-time email-verification token. */
public record VerificationTokenRequestDto(@NotBlank(message = MUST_NOT_BE_BLANK) String token) {}
