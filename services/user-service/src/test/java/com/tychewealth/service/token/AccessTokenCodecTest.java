package com.tychewealth.service.token;

import static com.tychewealth.constants.TestConstants.TEST_ACCESS_TOKEN_TTL_SECONDS;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_VALID;
import static com.tychewealth.constants.TestConstants.TEST_FORGOT_PASSWORD_TOKEN_TTL_SECONDS;
import static com.tychewealth.constants.TestConstants.TEST_JWT_SECRET;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_VALID;
import static com.tychewealth.constants.TestConstants.TEST_USERNAME_VALID;
import static com.tychewealth.constants.TestConstants.TEST_USER_ID;
import static com.tychewealth.constants.TestConstants.TEST_VERIFY_EMAIL_TOKEN_TTL_SECONDS;
import static com.tychewealth.constants.TestConstants.TEST_VERIFY_LOGIN_DEVICE_TOKEN_TTL_SECONDS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tychewealth.dto.auth.AuthTokenDto;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.enums.AccessTokenType;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.service.token.support.AccessTokenSupport;
import com.tychewealth.testdata.EntityBuilder;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AccessTokenCodecTest {

  private AccessTokenCodec accessTokenCodec;

  @BeforeEach
  void setUp() {
    accessTokenCodec =
        new AccessTokenCodec(
            new AccessTokenSupport(TEST_JWT_SECRET),
            TEST_ACCESS_TOKEN_TTL_SECONDS,
            TEST_VERIFY_EMAIL_TOKEN_TTL_SECONDS,
            TEST_VERIFY_LOGIN_DEVICE_TOKEN_TTL_SECONDS,
            TEST_FORGOT_PASSWORD_TOKEN_TTL_SECONDS);
  }

  @Test
  void extractUserIdReturnsSubjectForNormalAccessToken() {
    UserEntity user = buildUser();

    Long userId =
        accessTokenCodec.extractUserId(
            accessTokenCodec.generateToken(user, AccessTokenType.ACCESS).token());

    assertEquals(TEST_USER_ID, userId);
  }

  @Test
  void extractUserIdRejectsVerifyRegistrationToken() {
    UserEntity user = buildUser();

    String verifyRegistrationToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_EMAIL).token();

    assertThrows(
        AuthException.class, () -> accessTokenCodec.extractUserId(verifyRegistrationToken));
  }

  @Test
  void parseTokenForPurposeReturnsClaimsFromVerificationToken() {
    UserEntity user = buildUser();
    AuthTokenDto token = accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_EMAIL);

    AccessTokenCodec.ParsedPurposeToken parsedToken =
        accessTokenCodec.parseTokenForPurpose(token.token(), AccessTokenType.VERIFY_EMAIL);

    assertEquals(TEST_USER_ID, parsedToken.userId());
    assertEquals(token.jti(), parsedToken.tokenId());
    assertEquals(accessTokenCodec.extractExpiration(token.token()), parsedToken.expiresAt());
  }

  @Test
  void parseTokenForPurposeRejectsTokenWithDifferentPurpose() {
    UserEntity user = buildUser();
    AuthTokenDto token = accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_EMAIL);

    assertThrows(
        AuthException.class,
        () ->
            accessTokenCodec.parseTokenForPurpose(
                token.token(), AccessTokenType.VERIFY_LOGIN_DEVICE));
  }

  @Test
  void generateVerifyEmailTokenUsesTwentyFourHourTtl() {
    UserEntity user = buildUser();

    AuthTokenDto verifyRegistrationToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_EMAIL);

    assertEquals(TEST_VERIFY_EMAIL_TOKEN_TTL_SECONDS, verifyRegistrationToken.expiresIn());
  }

  @Test
  void generateVerifyLoginDeviceTokenUsesDedicatedTtl() {
    UserEntity user = buildUser();

    AuthTokenDto verifyLoginDeviceToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_LOGIN_DEVICE);

    assertEquals(TEST_VERIFY_LOGIN_DEVICE_TOKEN_TTL_SECONDS, verifyLoginDeviceToken.expiresIn());
  }

  @Test
  void generateForgotPasswordTokenUsesDedicatedTtl() {
    UserEntity user = buildUser();

    AuthTokenDto forgotPasswordToken =
        accessTokenCodec.generateToken(user, AccessTokenType.FORGOT_PASSWORD);

    assertEquals(TEST_FORGOT_PASSWORD_TOKEN_TTL_SECONDS, forgotPasswordToken.expiresIn());
  }

  @Test
  void generateAccessTokenIncludesTokenId() {
    UserEntity user = buildUser();

    AuthTokenDto accessToken = accessTokenCodec.generateToken(user, AccessTokenType.ACCESS);

    assertTrue(accessToken.jti() != null && !accessToken.jti().isBlank());
    assertEquals(accessToken.jti(), accessTokenCodec.extractTokenId(accessToken.token()));
  }

  @Test
  void generateAccessTokenUsesFiveMinuteLifetimeInResponseAndJwt() {
    AuthTokenDto token = accessTokenCodec.generateToken(buildUser(), AccessTokenType.ACCESS);
    Claims claims = new AccessTokenSupport(TEST_JWT_SECRET).parseValidatedClaims(token.token());

    assertEquals(300L, token.expiresIn());
    assertEquals(
        300L,
        claims.getExpiration().toInstant().getEpochSecond()
            - claims.getIssuedAt().toInstant().getEpochSecond());
  }

  @Test
  void parseAccessTokenRejectsExpiredToken() {
    Instant now = Instant.now();
    String expiredToken =
        Jwts.builder()
            .subject(String.valueOf(TEST_USER_ID))
            .id("expired-jti")
            .issuedAt(Date.from(now.minusSeconds(301)))
            .expiration(Date.from(now.minusSeconds(1)))
            .signWith(new AccessTokenSupport(TEST_JWT_SECRET).signingKey(), Jwts.SIG.HS256)
            .compact();

    assertThrows(AuthException.class, () -> accessTokenCodec.parseAccessToken(expiredToken));
  }

  private UserEntity buildUser() {
    UserEntity user =
        EntityBuilder.buildUser(TEST_EMAIL_VALID, TEST_USERNAME_VALID, TEST_PASSWORD_VALID);
    user.setId(TEST_USER_ID);
    return user;
  }
}
