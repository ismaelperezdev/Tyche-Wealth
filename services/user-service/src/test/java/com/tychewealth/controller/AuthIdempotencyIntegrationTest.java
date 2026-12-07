package com.tychewealth.controller;

import static com.tychewealth.constants.TestConstants.TEST_EMAIL_LAURA;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_CONFIRM_MISMATCH;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_NEW_VALID;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_VALID;
import static com.tychewealth.constants.TestConstants.TEST_REFRESH_TOKEN_EXISTING;
import static com.tychewealth.constants.TestConstants.TEST_USERNAME_LAURA;
import static com.tychewealth.testdata.EntityBuilder.buildRefreshToken;
import static com.tychewealth.testdata.EntityBuilder.buildTrustedDevice;
import static com.tychewealth.testdata.EntityBuilder.buildUser;
import static com.tychewealth.testhelper.AuthTestHelper.forgotPasswordStatus;
import static com.tychewealth.testhelper.AuthTestHelper.refresh;
import static com.tychewealth.testhelper.AuthTestHelper.resendVerificationStatus;
import static com.tychewealth.testhelper.AuthTestHelper.resetPasswordStatus;
import static com.tychewealth.testhelper.AuthTestHelper.verifyLoginDeviceStatus;
import static com.tychewealth.testhelper.AuthTestHelper.verifyRegistrationStatus;
import static com.tychewealth.testhelper.ConcurrentTestHelper.runConcurrently;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.config.AuthIntegrationTestConfig;
import com.tychewealth.config.AuthRateLimitConfig;
import com.tychewealth.dto.auth.AuthTokenDto;
import com.tychewealth.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.dto.email.request.EmailMessageDto;
import com.tychewealth.email.EmailSender;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.enums.AccessTokenType;
import com.tychewealth.enums.EmailSendResult;
import com.tychewealth.repository.RefreshTokenRepository;
import com.tychewealth.repository.TrustedDeviceRepository;
import com.tychewealth.repository.UserRepository;
import com.tychewealth.service.token.AccessTokenCodec;
import com.tychewealth.service.trusteddevice.TrustedDeviceManager;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@SpringBootTest(classes = AuthIntegrationTestConfig.class)
@ContextConfiguration(initializers = AuthIntegrationTestConfig.Initializer.class)
@AutoConfigureMockMvc
class AuthIdempotencyIntegrationTest {

  private static final String FORGOT_PASSWORD_KEY_PREFIX = "forgot-password:";

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private RefreshTokenRepository refreshTokenRepository;
  @Autowired private TrustedDeviceRepository trustedDeviceRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private EmailSender emailSender;
  @Autowired private AuthRateLimitConfig rateLimitConfig;
  @Autowired private StringRedisTemplate stringRedisTemplate;
  @Autowired private AccessTokenCodec accessTokenCodec;
  @Autowired private TrustedDeviceManager trustedDeviceManager;

  @BeforeEach
  void setUp() {
    refreshTokenRepository.deleteAll();
    trustedDeviceRepository.deleteAll();
    userRepository.deleteAll();
    rateLimitConfig.resetAll();
    reset(emailSender);
    when(emailSender.send(any(EmailMessageDto.class))).thenReturn(EmailSendResult.DELIVERED);
  }

  @Test
  void resendVerificationEmailConcurrentRetriesSendOnlyOneEmailAndKeepConsistentState()
      throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(false);
    user.setVerificationTokenExpiresAt(Instant.now().minusSeconds(5));
    UserEntity savedUser = userRepository.save(user);
    ResendVerificationEmailRequestDto requestDto =
        new ResendVerificationEmailRequestDto(TEST_EMAIL_LAURA);

    List<Integer> statuses =
        runConcurrently(
            () -> resendVerificationStatus(mockMvc, objectMapper, requestDto),
            () -> resendVerificationStatus(mockMvc, objectMapper, requestDto));

    assertEquals(List.of(204, 204), statuses);
    verify(emailSender, org.mockito.Mockito.times(1)).send(any(EmailMessageDto.class));

    UserEntity updatedUser = userRepository.findById(savedUser.getId()).orElseThrow();
    assertNotNull(updatedUser.getVerificationTokenExpiresAt());
    assertTrue(updatedUser.getVerificationTokenExpiresAt().isAfter(Instant.now()));
  }

  @Test
  void forgotPasswordConcurrentRetriesSendOnlyOneEmail() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.save(user);
    ForgotPasswordRequestDto requestDto = new ForgotPasswordRequestDto(TEST_EMAIL_LAURA);

    List<Integer> statuses =
        runConcurrently(
            () -> forgotPasswordStatus(mockMvc, objectMapper, requestDto),
            () -> forgotPasswordStatus(mockMvc, objectMapper, requestDto));

    assertEquals(List.of(204, 204), statuses);
    verify(emailSender, org.mockito.Mockito.times(1)).send(any(EmailMessageDto.class));
    assertNotNull(
        stringRedisTemplate.opsForValue().get(FORGOT_PASSWORD_KEY_PREFIX + savedUser.getId()));
  }

  @Test
  void verifyRegistrationTokenCanOnlyBeConsumedByOneConcurrentRequest() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(false);
    UserEntity savedUser = userRepository.save(user);
    AuthTokenDto verificationToken =
        accessTokenCodec.generateToken(savedUser, AccessTokenType.VERIFY_EMAIL);

    List<Integer> statuses =
        runConcurrently(
            () -> verifyRegistrationStatus(mockMvc, verificationToken.token(), null),
            () -> verifyRegistrationStatus(mockMvc, verificationToken.token(), null));

    assertEquals(List.of(204, 401), statuses.stream().sorted().toList());
    assertEquals(1L, trustedDeviceRepository.count());
    assertTrue(userRepository.findById(savedUser.getId()).orElseThrow().isVerified());
  }

  @Test
  void verifyLoginDeviceTokenCanOnlyBeConsumedByOneConcurrentRequest() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.save(user);
    AuthTokenDto verificationToken =
        accessTokenCodec.generateToken(savedUser, AccessTokenType.VERIFY_LOGIN_DEVICE);

    List<Integer> statuses =
        runConcurrently(
            () -> verifyLoginDeviceStatus(mockMvc, verificationToken.token(), null),
            () -> verifyLoginDeviceStatus(mockMvc, verificationToken.token(), null));

    assertEquals(List.of(204, 401), statuses.stream().sorted().toList());
    assertEquals(1L, trustedDeviceRepository.count());
  }

  @Test
  void concurrentDeviceRenewalAndRevocationLeaveTheOriginalDeviceRevoked() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.saveAndFlush(user);
    String trustedDeviceToken = "trusted-device-concurrent-revocation";
    Instant now = Instant.now();
    var trustedDevice =
        trustedDeviceRepository.saveAndFlush(
            buildTrustedDevice(trustedDeviceToken, savedUser, now.plusSeconds(3600), now));

    runConcurrently(
        () -> {
          MockHttpServletRequest request = new MockHttpServletRequest();
          request.setCookies(new Cookie("trusted_device", trustedDeviceToken));
          RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
          try {
            trustedDeviceManager.createTrustedDeviceCookie(savedUser);
          } finally {
            RequestContextHolder.resetRequestAttributes();
          }
          return null;
        },
        () -> {
          trustedDeviceManager.revokeTrustedDevice(savedUser.getId(), trustedDevice.getId());
          return null;
        });

    assertNotNull(
        trustedDeviceRepository.findById(trustedDevice.getId()).orElseThrow().getRevokedAt());
  }

  @Test
  void resetPasswordConsumesOnlyTheActiveRecoveryToken() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.save(user);
    AuthTokenDto recoveryToken =
        accessTokenCodec.generateToken(savedUser, AccessTokenType.FORGOT_PASSWORD);
    String recoveryKey = FORGOT_PASSWORD_KEY_PREFIX + savedUser.getId();
    stringRedisTemplate
        .opsForValue()
        .set(recoveryKey, recoveryToken.token(), Duration.ofSeconds(recoveryToken.expiresIn()));

    assertEquals(
        204,
        resetPasswordStatus(
            mockMvc,
            objectMapper,
            recoveryToken.token(),
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID));
    assertTrue(
        passwordEncoder.matches(
            TEST_PASSWORD_NEW_VALID,
            userRepository.findById(savedUser.getId()).orElseThrow().getPassword()));
    assertFalse(stringRedisTemplate.hasKey(recoveryKey));
    assertEquals(
        401,
        resetPasswordStatus(
            mockMvc,
            objectMapper,
            recoveryToken.token(),
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID));
  }

  @Test
  void resetPasswordRejectsTokenMissingOrDifferentFromActiveRedisToken() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.save(user);
    AuthTokenDto recoveryToken =
        accessTokenCodec.generateToken(savedUser, AccessTokenType.FORGOT_PASSWORD);
    String recoveryKey = FORGOT_PASSWORD_KEY_PREFIX + savedUser.getId();

    assertEquals(
        401,
        resetPasswordStatus(
            mockMvc,
            objectMapper,
            recoveryToken.token(),
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID));

    stringRedisTemplate
        .opsForValue()
        .set(recoveryKey, "different-token", Duration.ofSeconds(recoveryToken.expiresIn()));
    assertEquals(
        401,
        resetPasswordStatus(
            mockMvc,
            objectMapper,
            recoveryToken.token(),
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID));
    assertEquals("different-token", stringRedisTemplate.opsForValue().get(recoveryKey));
    assertTrue(
        passwordEncoder.matches(
            TEST_PASSWORD_VALID,
            userRepository.findById(savedUser.getId()).orElseThrow().getPassword()));
  }

  @Test
  void resetPasswordRejectsMismatchedPasswordsWithoutConsumingTheToken() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.save(user);
    AuthTokenDto recoveryToken =
        accessTokenCodec.generateToken(savedUser, AccessTokenType.FORGOT_PASSWORD);
    String recoveryKey = FORGOT_PASSWORD_KEY_PREFIX + savedUser.getId();
    stringRedisTemplate
        .opsForValue()
        .set(recoveryKey, recoveryToken.token(), Duration.ofSeconds(recoveryToken.expiresIn()));

    assertEquals(
        400,
        resetPasswordStatus(
            mockMvc,
            objectMapper,
            recoveryToken.token(),
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_CONFIRM_MISMATCH));

    assertEquals(recoveryToken.token(), stringRedisTemplate.opsForValue().get(recoveryKey));
    assertTrue(
        passwordEncoder.matches(
            TEST_PASSWORD_VALID,
            userRepository.findById(savedUser.getId()).orElseThrow().getPassword()));
  }

  @Test
  void resetPasswordRevokesExistingRefreshTokens() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.save(user);
    refreshTokenRepository.save(
        buildRefreshToken(
            TEST_REFRESH_TOKEN_EXISTING, savedUser, Instant.now().plusSeconds(3600), false));
    AuthTokenDto accessToken = accessTokenCodec.generateToken(savedUser, AccessTokenType.ACCESS);
    stringRedisTemplate
        .opsForValue()
        .set(
            "auth:access-token:active:user:" + savedUser.getId(),
            accessToken.jti(),
            Duration.ofSeconds(accessToken.expiresIn()));
    AuthTokenDto recoveryToken =
        accessTokenCodec.generateToken(savedUser, AccessTokenType.FORGOT_PASSWORD);
    stringRedisTemplate
        .opsForValue()
        .set(
            FORGOT_PASSWORD_KEY_PREFIX + savedUser.getId(),
            recoveryToken.token(),
            Duration.ofSeconds(recoveryToken.expiresIn()));

    assertEquals(
        204,
        resetPasswordStatus(
            mockMvc,
            objectMapper,
            recoveryToken.token(),
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID));

    refresh(mockMvc, objectMapper, TEST_REFRESH_TOKEN_EXISTING)
        .andExpect(status().isUnauthorized());
    assertEquals(
        "revoked",
        stringRedisTemplate
            .opsForValue()
            .get("auth:access-token:active:user:" + savedUser.getId()));
  }

  @Test
  void onlyOneConcurrentResetCanConsumeTheActiveRecoveryToken() throws Exception {
    UserEntity user = buildUser(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, null);
    user.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));
    user.setVerified(true);
    UserEntity savedUser = userRepository.save(user);
    AuthTokenDto recoveryToken =
        accessTokenCodec.generateToken(savedUser, AccessTokenType.FORGOT_PASSWORD);
    stringRedisTemplate
        .opsForValue()
        .set(
            FORGOT_PASSWORD_KEY_PREFIX + savedUser.getId(),
            recoveryToken.token(),
            Duration.ofSeconds(recoveryToken.expiresIn()));

    List<Integer> statuses =
        runConcurrently(
            () ->
                resetPasswordStatus(
                    mockMvc,
                    objectMapper,
                    recoveryToken.token(),
                    TEST_PASSWORD_NEW_VALID,
                    TEST_PASSWORD_NEW_VALID),
            () ->
                resetPasswordStatus(
                    mockMvc,
                    objectMapper,
                    recoveryToken.token(),
                    TEST_PASSWORD_NEW_VALID,
                    TEST_PASSWORD_NEW_VALID));

    assertEquals(List.of(204, 401), statuses.stream().sorted().toList());
    assertFalse(stringRedisTemplate.hasKey(FORGOT_PASSWORD_KEY_PREFIX + savedUser.getId()));
  }
}
