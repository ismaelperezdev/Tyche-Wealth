package com.tychewealth.service.helper.auth;

import static com.tychewealth.constants.LogConstants.AUTH;
import static com.tychewealth.constants.LogConstants.REQUEST_SUCCESS;
import static com.tychewealth.constants.LogConstants.RESET_PASSWORD_ACTION;
import static com.tychewealth.constants.LogConstants.USER_ID;

import com.tychewealth.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.enums.AccessTokenType;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.repository.UserRepository;
import com.tychewealth.service.token.AccessTokenCodec;
import com.tychewealth.service.token.TokenStateStore;
import com.tychewealth.service.token.support.OneTimeTokenGuard;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Validates a password-recovery token and applies its password change exactly once. */
@Slf4j
@Component
@AllArgsConstructor
public class AuthResetPasswordHelper {

  private final AccessTokenCodec accessTokenCodec;
  private final OneTimeTokenGuard oneTimeTokenGuard;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final AuthRefreshTokenHelper authRefreshTokenHelper;
  private final TokenStateStore tokenStateStore;

  public void resetPassword(ResetPasswordRequestDto requestDto) {
    var parsedToken =
        accessTokenCodec.parseTokenForPurpose(
            requestDto.getToken(), AccessTokenType.FORGOT_PASSWORD);
    UserEntity user =
        userRepository
            .findByIdForUpdate(parsedToken.userId())
            .orElseThrow(
                () ->
                    new AuthException(ErrorDefinition.UNAUTHORIZED, null, HttpStatus.UNAUTHORIZED));

    oneTimeTokenGuard.consumeRecoveryToken(
        user.getId(), requestDto.getToken(), parsedToken.tokenId(), parsedToken.expiresAt());

    user.setPassword(passwordEncoder.encode(requestDto.getNewPassword()));
    userRepository.save(user);
    authRefreshTokenHelper.revokeActiveTokensByUserId(user.getId());
    tokenStateStore.invalidateActiveAccessToken(user.getId());

    log.info(REQUEST_SUCCESS + USER_ID, AUTH, RESET_PASSWORD_ACTION, user.getId());
  }
}
