package com.tychewealth.dto.ratelimit;

import com.tychewealth.ratelimit.RateLimitRule;
import com.tychewealth.ratelimit.support.AuthRateLimitKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Binds and validates the request quotas configured for authentication endpoints.
 *
 * <p>Provides one policy per protected authentication flow and supplies conservative defaults when
 * a policy is omitted. Each policy defines the maximum number of requests and the duration of its
 * rate-limit window in seconds.
 */
@Validated
@ConfigurationProperties(prefix = "app.auth")
public record AuthRateLimitPropertiesDto(
    @Valid RateLimitDto loginRateLimit,
    @Valid RateLimitDto registerRateLimit,
    @Valid RateLimitDto refreshRateLimit,
    @Valid RateLimitDto forgotPasswordRateLimit,
    @Valid RateLimitDto resetPasswordRateLimit,
    @Valid RateLimitDto resendVerificationRateLimit,
    @Valid RateLimitDto verifyLoginDeviceRateLimit,
    @Valid RateLimitDto verifyRegistrationRateLimit,
    @Valid RateLimitDto logoutRateLimit,
    @Valid RateLimitDto userRetrieveRateLimit,
    @Valid RateLimitDto userUpdateRateLimit,
    @Valid RateLimitDto userDeleteRateLimit,
    @Valid RateLimitDto userUpdatePasswordRateLimit,
    @Valid RateLimitDto userRetrieveTrustedDevicesRateLimit,
    @Valid RateLimitDto userDeleteTrustedDeviceRateLimit) {

  public AuthRateLimitPropertiesDto {
    loginRateLimit = loginRateLimit == null ? new RateLimitDto(10, 60) : loginRateLimit;
    registerRateLimit = registerRateLimit == null ? new RateLimitDto(5, 300) : registerRateLimit;
    refreshRateLimit = refreshRateLimit == null ? new RateLimitDto(10, 60) : refreshRateLimit;
    forgotPasswordRateLimit =
        forgotPasswordRateLimit == null ? new RateLimitDto(2, 3600) : forgotPasswordRateLimit;
    resetPasswordRateLimit =
        resetPasswordRateLimit == null ? new RateLimitDto(5, 3600) : resetPasswordRateLimit;
    resendVerificationRateLimit =
        resendVerificationRateLimit == null
            ? new RateLimitDto(2, 3600)
            : resendVerificationRateLimit;
    verifyLoginDeviceRateLimit =
        verifyLoginDeviceRateLimit == null ? new RateLimitDto(3, 900) : verifyLoginDeviceRateLimit;
    verifyRegistrationRateLimit =
        verifyRegistrationRateLimit == null
            ? new RateLimitDto(5, 3600)
            : verifyRegistrationRateLimit;
    logoutRateLimit = logoutRateLimit == null ? new RateLimitDto(10, 60) : logoutRateLimit;
    userRetrieveRateLimit =
        userRetrieveRateLimit == null ? new RateLimitDto(60, 60) : userRetrieveRateLimit;
    userUpdateRateLimit =
        userUpdateRateLimit == null ? new RateLimitDto(10, 60) : userUpdateRateLimit;
    userDeleteRateLimit =
        userDeleteRateLimit == null ? new RateLimitDto(3, 3600) : userDeleteRateLimit;
    userUpdatePasswordRateLimit =
        userUpdatePasswordRateLimit == null
            ? new RateLimitDto(5, 900)
            : userUpdatePasswordRateLimit;
    userRetrieveTrustedDevicesRateLimit =
        userRetrieveTrustedDevicesRateLimit == null
            ? new RateLimitDto(30, 60)
            : userRetrieveTrustedDevicesRateLimit;
    userDeleteTrustedDeviceRateLimit =
        userDeleteTrustedDeviceRateLimit == null
            ? new RateLimitDto(10, 60)
            : userDeleteTrustedDeviceRateLimit;
  }

  public RateLimitRule ruleFor(AuthRateLimitKey key) {
    return key.rule(this);
  }

  /** Describes the request quota and time window for one rate-limited operation. */
  public record RateLimitDto(@Positive int maxRequests, @Positive long windowSeconds) {}
}
