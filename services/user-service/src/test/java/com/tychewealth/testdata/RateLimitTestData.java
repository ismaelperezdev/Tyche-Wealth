package com.tychewealth.testdata;

import static com.tychewealth.constants.ApiConstants.AUTH_FORGOT_PASSWORD_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_LOGIN_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_LOGOUT_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_REFRESH_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_REGISTER_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_RESEND_VERIFICATION_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_RESET_PASSWORD_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_VERIFY_LOGIN_DEVICE_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_VERIFY_REGISTRATION_URL;
import static com.tychewealth.constants.ApiConstants.USER_ME_PASSWORD_URL;
import static com.tychewealth.constants.ApiConstants.USER_ME_TRUSTED_DEVICES_URL;
import static com.tychewealth.constants.ApiConstants.USER_ME_URL;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_VALID;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_VALID;
import static com.tychewealth.constants.TestConstants.TEST_REFRESH_TOKEN_MISSING;
import static com.tychewealth.constants.TestConstants.TEST_USERNAME_VALID;

import com.tychewealth.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.dto.auth.request.LoginRequestDto;
import com.tychewealth.dto.auth.request.RefreshTokenRequestDto;
import com.tychewealth.dto.auth.request.RegisterRequestDto;
import com.tychewealth.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.dto.auth.request.VerificationTokenRequestDto;
import com.tychewealth.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.dto.user.request.UserUpdateRequestDto;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;
import org.springframework.http.HttpMethod;

public final class RateLimitTestData {

  private RateLimitTestData() {}

  public static Stream<Arguments> rateLimitedEndpoints() {
    ResetPasswordRequestDto resetPasswordRequest = new ResetPasswordRequestDto();
    resetPasswordRequest.setToken("invalid-token");
    resetPasswordRequest.setNewPassword(TEST_PASSWORD_VALID);
    resetPasswordRequest.setConfirmNewPassword(TEST_PASSWORD_VALID);

    return Stream.of(
        Arguments.of(
            new RateLimitScenario(
                "login",
                "AUTH_LOGIN",
                HttpMethod.POST,
                AUTH_LOGIN_URL,
                new LoginRequestDto(TEST_EMAIL_VALID, TEST_PASSWORD_VALID),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "register",
                "AUTH_REGISTER",
                HttpMethod.POST,
                AUTH_REGISTER_URL,
                new RegisterRequestDto(TEST_EMAIL_VALID, TEST_USERNAME_VALID, TEST_PASSWORD_VALID),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "refresh",
                "AUTH_REFRESH",
                HttpMethod.POST,
                AUTH_REFRESH_URL,
                new RefreshTokenRequestDto(TEST_REFRESH_TOKEN_MISSING),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "forgot password",
                "AUTH_FORGOT_PASSWORD",
                HttpMethod.POST,
                AUTH_FORGOT_PASSWORD_URL,
                new ForgotPasswordRequestDto(TEST_EMAIL_VALID),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "reset password",
                "AUTH_RESET_PASSWORD",
                HttpMethod.POST,
                AUTH_RESET_PASSWORD_URL,
                resetPasswordRequest,
                false)),
        Arguments.of(
            new RateLimitScenario(
                "resend verification",
                "AUTH_RESEND_VERIFICATION",
                HttpMethod.POST,
                AUTH_RESEND_VERIFICATION_URL,
                new ResendVerificationEmailRequestDto(TEST_EMAIL_VALID),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "verify login device",
                "AUTH_VERIFY_LOGIN_DEVICE",
                HttpMethod.POST,
                AUTH_VERIFY_LOGIN_DEVICE_URL,
                new VerificationTokenRequestDto("invalid-token"),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "verify registration",
                "AUTH_VERIFY_REGISTRATION",
                HttpMethod.POST,
                AUTH_VERIFY_REGISTRATION_URL,
                new VerificationTokenRequestDto("invalid-token"),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "logout",
                "AUTH_LOGOUT",
                HttpMethod.POST,
                AUTH_LOGOUT_URL,
                new RefreshTokenRequestDto(TEST_REFRESH_TOKEN_MISSING),
                false)),
        Arguments.of(
            new RateLimitScenario(
                "retrieve user", "USER_RETRIEVE", HttpMethod.GET, USER_ME_URL, null, true, 200)),
        Arguments.of(
            new RateLimitScenario(
                "update user",
                "USER_UPDATE",
                HttpMethod.PATCH,
                USER_ME_URL,
                new UserUpdateRequestDto(TEST_USERNAME_VALID),
                true,
                200)),
        Arguments.of(
            new RateLimitScenario(
                "delete user", "USER_DELETE", HttpMethod.DELETE, USER_ME_URL, null, true, 204)),
        Arguments.of(
            new RateLimitScenario(
                "update password",
                "USER_UPDATE_PASSWORD",
                HttpMethod.PATCH,
                USER_ME_PASSWORD_URL,
                new UserPasswordUpdateRequestDto(
                    TEST_PASSWORD_VALID, TEST_PASSWORD_VALID, TEST_PASSWORD_VALID),
                true,
                204)),
        Arguments.of(
            new RateLimitScenario(
                "retrieve trusted devices",
                "USER_RETRIEVE_TRUSTED_DEVICES",
                HttpMethod.GET,
                USER_ME_TRUSTED_DEVICES_URL,
                null,
                true,
                200)),
        Arguments.of(
            new RateLimitScenario(
                "delete trusted device",
                "USER_DELETE_TRUSTED_DEVICE",
                HttpMethod.DELETE,
                USER_ME_TRUSTED_DEVICES_URL + "/1",
                null,
                true,
                204)));
  }
}
