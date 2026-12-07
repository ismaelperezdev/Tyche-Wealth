package com.tychewealth.ratelimit.support;

import com.tychewealth.dto.ratelimit.AuthRateLimitPropertiesDto;
import com.tychewealth.enums.AuthMetricEnum;
import com.tychewealth.ratelimit.RateLimitRule;
import java.time.Duration;
import java.util.function.Function;

/** Defines User Service rate-limit policies and their optional metrics. */
public enum AuthRateLimitKey {
  AUTH_LOGIN(
      "rate-limit:auth:login",
      AuthRateLimitPropertiesDto::loginRateLimit,
      AuthMetricEnum.LOGIN_REQUESTS,
      AuthMetricEnum.LOGIN_RATE_LIMITED,
      AuthMetricEnum.LOGIN_RATE_LIMIT_STORE_UNAVAILABLE),
  AUTH_REGISTER(
      "rate-limit:auth:register",
      AuthRateLimitPropertiesDto::registerRateLimit,
      AuthMetricEnum.REGISTER_REQUESTS,
      AuthMetricEnum.REGISTER_RATE_LIMITED,
      AuthMetricEnum.REGISTER_RATE_LIMIT_STORE_UNAVAILABLE),
  AUTH_REFRESH(
      "rate-limit:auth:refresh",
      AuthRateLimitPropertiesDto::refreshRateLimit,
      AuthMetricEnum.REFRESH_REQUESTS,
      AuthMetricEnum.REFRESH_RATE_LIMITED,
      null),
  AUTH_FORGOT_PASSWORD(
      "rate-limit:auth:forgot-password",
      AuthRateLimitPropertiesDto::forgotPasswordRateLimit,
      null,
      null,
      null),
  AUTH_RESET_PASSWORD(
      "rate-limit:auth:reset-password",
      AuthRateLimitPropertiesDto::resetPasswordRateLimit,
      null,
      null,
      null),
  AUTH_RESEND_VERIFICATION(
      "rate-limit:auth:resend-verification",
      AuthRateLimitPropertiesDto::resendVerificationRateLimit,
      null,
      null,
      null),
  AUTH_VERIFY_LOGIN_DEVICE(
      "rate-limit:auth:verify-login-device",
      AuthRateLimitPropertiesDto::verifyLoginDeviceRateLimit,
      null,
      null,
      null),
  AUTH_VERIFY_REGISTRATION(
      "rate-limit:auth:verify-registration",
      AuthRateLimitPropertiesDto::verifyRegistrationRateLimit,
      null,
      null,
      null),
  AUTH_LOGOUT(
      "rate-limit:auth:logout", AuthRateLimitPropertiesDto::logoutRateLimit, null, null, null),
  USER_RETRIEVE(
      "rate-limit:user:retrieve",
      AuthRateLimitPropertiesDto::userRetrieveRateLimit,
      null,
      null,
      null),
  USER_UPDATE(
      "rate-limit:user:update", AuthRateLimitPropertiesDto::userUpdateRateLimit, null, null, null),
  USER_DELETE(
      "rate-limit:user:delete", AuthRateLimitPropertiesDto::userDeleteRateLimit, null, null, null),
  USER_UPDATE_PASSWORD(
      "rate-limit:user:update-password",
      AuthRateLimitPropertiesDto::userUpdatePasswordRateLimit,
      null,
      null,
      null),
  USER_RETRIEVE_TRUSTED_DEVICES(
      "rate-limit:user:retrieve-trusted-devices",
      AuthRateLimitPropertiesDto::userRetrieveTrustedDevicesRateLimit,
      null,
      null,
      null),
  USER_DELETE_TRUSTED_DEVICE(
      "rate-limit:user:delete-trusted-device",
      AuthRateLimitPropertiesDto::userDeleteTrustedDeviceRateLimit,
      null,
      null,
      null);

  private final String namespace;
  private final Function<AuthRateLimitPropertiesDto, AuthRateLimitPropertiesDto.RateLimitDto>
      propertiesResolver;
  private final AuthMetricEnum requestMetric;
  private final AuthMetricEnum rejectionMetric;
  private final AuthMetricEnum storeFailureMetric;

  AuthRateLimitKey(
      String namespace,
      Function<AuthRateLimitPropertiesDto, AuthRateLimitPropertiesDto.RateLimitDto>
          propertiesResolver,
      AuthMetricEnum requestMetric,
      AuthMetricEnum rejectionMetric,
      AuthMetricEnum storeFailureMetric) {
    this.namespace = namespace;
    this.propertiesResolver = propertiesResolver;
    this.requestMetric = requestMetric;
    this.rejectionMetric = rejectionMetric;
    this.storeFailureMetric = storeFailureMetric;
  }

  public String namespace() {
    return namespace;
  }

  public AuthMetricEnum requestMetric() {
    return requestMetric;
  }

  public AuthMetricEnum rejectionMetric() {
    return rejectionMetric;
  }

  public AuthMetricEnum storeFailureMetric() {
    return storeFailureMetric;
  }

  public RateLimitRule rule(AuthRateLimitPropertiesDto properties) {
    AuthRateLimitPropertiesDto.RateLimitDto configured = propertiesResolver.apply(properties);
    return new RateLimitRule(
        namespace, configured.maxRequests(), Duration.ofSeconds(configured.windowSeconds()));
  }
}
