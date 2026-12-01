package com.tychewealth.service.helper.auth;

import static com.tychewealth.constants.AuthConstants.VERIFY_LOGIN_DEVICE_TOKEN_PURPOSE;

import com.tychewealth.entity.UserEntity;
import com.tychewealth.enums.AccessTokenType;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.repository.UserRepository;
import com.tychewealth.service.token.AccessTokenCodec;
import com.tychewealth.service.token.support.OneTimeTokenGuard;
import com.tychewealth.service.trusteddevice.TrustedDeviceManager;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Completes login-device verification using a purpose-specific authentication token.
 *
 * <p>Validates the token through {@link AccessTokenCodec}, loads the active user, and delegates
 * trusted-device cookie creation to {@link TrustedDeviceManager}. Invalid or missing credentials
 * are translated into the service's authentication errors before any device state is created.
 */
@Component
@AllArgsConstructor
public class AuthVerifyLoginDeviceHelper {

  private final AccessTokenCodec accessTokenCodec;
  private final OneTimeTokenGuard oneTimeTokenGuard;
  private final UserRepository userRepository;
  private final TrustedDeviceManager trustedDeviceManager;

  public ResponseCookie verify(String token) {
    if (token == null || token.isBlank()) {
      throw new AuthException(ErrorDefinition.GENERIC_BAD_REQUEST, null, HttpStatus.BAD_REQUEST);
    }

    var parsedToken =
        accessTokenCodec.parseTokenForPurpose(token, AccessTokenType.VERIFY_LOGIN_DEVICE);
    UserEntity user =
        userRepository
            .findByIdAndDeletedAtIsNull(parsedToken.userId())
            .orElseThrow(
                () ->
                    new AuthException(ErrorDefinition.UNAUTHORIZED, null, HttpStatus.UNAUTHORIZED));

    oneTimeTokenGuard.consume(
        VERIFY_LOGIN_DEVICE_TOKEN_PURPOSE, parsedToken.tokenId(), parsedToken.expiresAt());

    return trustedDeviceManager.createTrustedDeviceCookie(user);
  }
}
