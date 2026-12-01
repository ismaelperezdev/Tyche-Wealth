package com.tychewealth.service.helper.auth;

import static com.tychewealth.constants.AuthConstants.VERIFY_REGISTRATION_TOKEN_PURPOSE;

import com.tychewealth.constants.LogConstants;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.enums.AccessTokenType;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.repository.UserRepository;
import com.tychewealth.service.token.AccessTokenCodec;
import com.tychewealth.service.token.support.OneTimeTokenGuard;
import com.tychewealth.service.trusteddevice.TrustedDeviceManager;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Completes registration email verification for an active user account.
 *
 * <p>Validates the email-verification token, marks the user as verified, clears the persisted
 * verification expiry, and creates the trusted-device cookie used by the authenticated flow.
 * Repeated verification for an already verified user remains idempotent from the account-state
 * perspective.
 */
@Slf4j
@Component
@AllArgsConstructor
public class AuthVerifyEmailHelper {

  private final AccessTokenCodec accessTokenCodec;
  private final OneTimeTokenGuard oneTimeTokenGuard;
  private final UserRepository userRepository;
  private final TrustedDeviceManager trustedDeviceManager;

  public ResponseCookie verify(String token) {
    if (token == null || token.isBlank()) {
      log.warn(
          LogConstants.REQUEST_CONFLICT,
          LogConstants.AUTH,
          LogConstants.VERIFY_REGISTRATION_ACTION,
          "missing verification token");
      throw new AuthException(ErrorDefinition.GENERIC_BAD_REQUEST, null, HttpStatus.BAD_REQUEST);
    }

    var parsedToken = accessTokenCodec.parseTokenForPurpose(token, AccessTokenType.VERIFY_EMAIL);
    UserEntity user =
        userRepository
            .findByIdAndDeletedAtIsNull(parsedToken.userId())
            .orElseThrow(
                () ->
                    new AuthException(ErrorDefinition.UNAUTHORIZED, null, HttpStatus.UNAUTHORIZED));

    oneTimeTokenGuard.consume(
        VERIFY_REGISTRATION_TOKEN_PURPOSE, parsedToken.tokenId(), parsedToken.expiresAt());

    if (user.isVerified()) {
      log.info(
          LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
          LogConstants.AUTH,
          LogConstants.VERIFY_REGISTRATION_ACTION,
          user.getId());
      return trustedDeviceManager.createTrustedDeviceCookie(user);
    }

    user.setVerified(true);
    user.setVerificationTokenExpiresAt(null);
    userRepository.save(user);
    log.info(
        LogConstants.REQUEST_SUCCESS + LogConstants.USER_ID,
        LogConstants.AUTH,
        LogConstants.VERIFY_REGISTRATION_ACTION,
        user.getId());

    return trustedDeviceManager.createTrustedDeviceCookie(user);
  }
}
