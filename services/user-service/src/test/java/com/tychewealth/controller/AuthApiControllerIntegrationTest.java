package com.tychewealth.controller;

import static com.tychewealth.constants.ApiConstants.AUTH_BASE_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_FORGOT_PASSWORD_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_REFRESH_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_RESEND_VERIFICATION_URL;
import static com.tychewealth.constants.ApiConstants.AUTH_RESET_PASSWORD_URL;
import static com.tychewealth.constants.AuthConstants.TOKEN_TYPE_BEARER;
import static com.tychewealth.constants.CommonConstants.FIELD_EMAIL;
import static com.tychewealth.constants.CommonConstants.FIELD_ID;
import static com.tychewealth.constants.CommonConstants.FIELD_USERNAME;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_LOGIN_FAILURE;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_LOGIN_INVALID_CREDENTIALS;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_LOGIN_RATE_LIMITED;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_LOGIN_REQUESTS;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_LOGIN_SUCCESS;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REFRESH_RATE_LIMITED;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REFRESH_REQUESTS;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REFRESH_SUCCESS;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REFRESH_TOKEN_ISSUED;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REFRESH_TOKEN_REVOKED;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REGISTER_CONFLICT;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REGISTER_FAILURE;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REGISTER_RATE_LIMITED;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REGISTER_REQUESTS;
import static com.tychewealth.constants.MetricConstants.METRIC_AUTH_REGISTER_SUCCESS;
import static com.tychewealth.constants.RedisConstants.AUTH_LOGIN_DEVICE_EMAIL_COOLDOWN_NAMESPACE;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_LAURA;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_INVALID;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_VALID;
import static com.tychewealth.constants.TestConstants.TEST_REFRESH_TOKEN_EXISTING;
import static com.tychewealth.constants.TestConstants.TEST_REFRESH_TOKEN_MISSING;
import static com.tychewealth.constants.TestConstants.TEST_REFRESH_TOKEN_PEPPER;
import static com.tychewealth.constants.TestConstants.TEST_TRUSTED_DEVICE_COOKIE_NAME;
import static com.tychewealth.constants.TestConstants.TEST_USERNAME_LAURA;
import static com.tychewealth.constants.TestConstants.TEST_VERIFY_REGISTRATION_PATH;
import static com.tychewealth.testdata.EntityBuilder.buildRefreshToken;
import static com.tychewealth.testdata.EntityBuilder.buildTrustedDevice;
import static com.tychewealth.testhelper.AuthTestHelper.login;
import static com.tychewealth.testhelper.AuthTestHelper.loginRequest;
import static com.tychewealth.testhelper.AuthTestHelper.logout;
import static com.tychewealth.testhelper.AuthTestHelper.refresh;
import static com.tychewealth.testhelper.AuthTestHelper.registerRequest;
import static com.tychewealth.testhelper.AuthTestHelper.seedTrustedDevice;
import static com.tychewealth.testhelper.AuthTestHelper.verifyLoginDeviceRequest;
import static com.tychewealth.testhelper.AuthTestHelper.verifyRegistrationRequest;
import static com.tychewealth.testhelper.MetricsTestHelper.counterValue;
import static com.tychewealth.utils.Utils.hmacSha256Hex;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.config.AuthIntegrationTestConfig;
import com.tychewealth.config.AuthRateLimitConfig;
import com.tychewealth.dto.auth.AuthTokenDto;
import com.tychewealth.dto.auth.LoginResponseDto;
import com.tychewealth.dto.auth.RefreshTokenResponseDto;
import com.tychewealth.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.dto.auth.request.LoginRequestDto;
import com.tychewealth.dto.auth.request.RegisterRequestDto;
import com.tychewealth.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.dto.email.request.EmailMessageDto;
import com.tychewealth.email.EmailSender;
import com.tychewealth.entity.RefreshTokenEntity;
import com.tychewealth.entity.TrustedDeviceEntity;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.enums.AccessTokenType;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.ratelimit.RateLimitStore;
import com.tychewealth.repository.RefreshTokenRepository;
import com.tychewealth.repository.TrustedDeviceRepository;
import com.tychewealth.repository.UserRepository;
import com.tychewealth.service.token.AccessTokenCodec;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = AuthIntegrationTestConfig.class)
@ContextConfiguration(initializers = AuthIntegrationTestConfig.Initializer.class)
@AutoConfigureMockMvc
class AuthApiControllerIntegrationTest {

  private static final Pattern VERIFY_REGISTRATION_TOKEN_PATTERN =
      Pattern.compile("token=([^\"&]+)");
  private static final String TEST_REFRESH_TOKEN_REVOKED = "revoked-refresh-token";
  private static final String TEST_REFRESH_TOKEN_EXPIRED = "expired-refresh-token";
  private static final String TEST_REFRESH_TOKEN_METRICS = "metrics-refresh-token";

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @Autowired private UserRepository userRepository;
  @Autowired private RefreshTokenRepository refreshTokenRepository;
  @Autowired private TrustedDeviceRepository trustedDeviceRepository;
  @Autowired private MeterRegistry meterRegistry;
  @Autowired private AuthRateLimitConfig rateLimitConfig;
  @Autowired private RateLimitStore rateLimitStore;

  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private AccessTokenCodec accessTokenCodec;
  @Autowired private EmailSender emailSender;

  private RegisterRequestDto validRequest;
  private LoginRequestDto validLoginRequest;
  private RegisterRequestDto conflictByEmailRequest;
  private RegisterRequestDto conflictByUsernameRequest;
  private UserEntity existingEmailUser;
  private UserEntity existingUsernameUser;
  private UserEntity existingLoginUser;
  private Cookie trustedDeviceCookie;

  @BeforeEach
  void setUp() {
    refreshTokenRepository.deleteAll();
    trustedDeviceRepository.deleteAll();
    userRepository.deleteAll();
    rateLimitConfig.resetAll();
    rateLimitStore.resetNamespace(AUTH_LOGIN_DEVICE_EMAIL_COOLDOWN_NAMESPACE);
    reset(emailSender);
    org.mockito.Mockito.when(
            emailSender.send(org.mockito.ArgumentMatchers.any(EmailMessageDto.class)))
        .thenReturn(com.tychewealth.enums.EmailSendResult.DELIVERED);
    validRequest =
        new RegisterRequestDto(TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, TEST_PASSWORD_VALID);
    conflictByEmailRequest =
        new RegisterRequestDto(validRequest.getEmail(), "carlosmartin", TEST_PASSWORD_VALID);
    conflictByUsernameRequest =
        new RegisterRequestDto(
            "pablo.ortega@tychewealth.com", validRequest.getUsername(), TEST_PASSWORD_VALID);

    existingEmailUser = new UserEntity();
    existingEmailUser.setEmail(validRequest.getEmail());
    existingEmailUser.setUsername("anabelruiz");
    existingEmailUser.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));

    existingUsernameUser = new UserEntity();
    existingUsernameUser.setEmail("mario.santos@tychewealth.com");
    existingUsernameUser.setUsername(validRequest.getUsername());
    existingUsernameUser.setPassword(passwordEncoder.encode(TEST_PASSWORD_VALID));

    existingLoginUser = new UserEntity();
    existingLoginUser.setEmail(validRequest.getEmail());
    existingLoginUser.setUsername(validRequest.getUsername());
    existingLoginUser.setPassword(passwordEncoder.encode(validRequest.getPassword()));
    existingLoginUser.setVerified(true);

    validLoginRequest = new LoginRequestDto(validRequest.getEmail(), validRequest.getPassword());
  }

  @Test
  void registerCreatesUserWhenRequestIsValid() throws Exception {
    double requestsBefore = counterValue(meterRegistry, METRIC_AUTH_REGISTER_REQUESTS);
    double successBefore = counterValue(meterRegistry, METRIC_AUTH_REGISTER_SUCCESS);

    registerRequest(mockMvc, objectMapper, validRequest)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$." + FIELD_ID).isNumber())
        .andExpect(jsonPath("$." + FIELD_EMAIL).value(validRequest.getEmail()))
        .andExpect(jsonPath("$." + FIELD_USERNAME).value(validRequest.getUsername()))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.password").doesNotExist());

    UserEntity created =
        userRepository.findByEmailIncludingDeleted(validRequest.getEmail()).orElseThrow();
    assertNotNull(created.getId());
    assertNotEquals(validRequest.getPassword(), created.getPassword());
    assertTrue(passwordEncoder.matches(validRequest.getPassword(), created.getPassword()));
    assertNotNull(created.getVerificationTokenExpiresAt());
    assertTrue(created.getVerificationTokenExpiresAt().isAfter(Instant.now()));
    assertEquals(requestsBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REGISTER_REQUESTS));
    assertEquals(successBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REGISTER_SUCCESS));
  }

  @Test
  void registerSendsVerificationEmailWithWorkingVerifyLink() throws Exception {
    registerRequest(mockMvc, objectMapper, validRequest).andExpect(status().isCreated());

    ArgumentCaptor<EmailMessageDto> emailCaptor = ArgumentCaptor.forClass(EmailMessageDto.class);
    verify(emailSender).send(emailCaptor.capture());

    EmailMessageDto sentEmail = emailCaptor.getValue();
    assertEquals(validRequest.getEmail(), sentEmail.to());
    assertEquals("Verify your email", sentEmail.subject());
    assertTrue(sentEmail.html().contains("/auth" + TEST_VERIFY_REGISTRATION_PATH));
    assertTrue(sentEmail.html().contains("24 hours"));
    assertTrue(sentEmail.text().contains("24 hours"));

    String token = extractVerificationToken(sentEmail.html());

    verifyRegistrationRequest(mockMvc, token)
        .andExpect(status().isNoContent())
        .andExpect(
            result ->
                assertTrue(
                    result
                        .getResponse()
                        .getHeader(HttpHeaders.SET_COOKIE)
                        .contains(TEST_TRUSTED_DEVICE_COOKIE_NAME + "=")));

    UserEntity verifiedUser =
        userRepository.findByEmailIncludingDeleted(validRequest.getEmail()).orElseThrow();
    assertTrue(verifiedUser.isVerified());
    assertNull(verifiedUser.getVerificationTokenExpiresAt());
    assertEquals(1, trustedDeviceRepository.count());
  }

  @Test
  void verifyRegistrationReturnsNoContentAndMarksUserVerifiedWhenTokenIsValid() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto verifyEmailToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_EMAIL);

    verifyRegistrationRequest(mockMvc, verifyEmailToken.token()).andExpect(status().isNoContent());

    UserEntity verifiedUser = userRepository.findById(user.getId()).orElseThrow();
    assertTrue(verifiedUser.isVerified());
    assertNull(verifiedUser.getVerificationTokenExpiresAt());
  }

  @Test
  void verifyRegistrationTokenCannotBeReusedWhenUserWasAlreadyVerified() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto verifyEmailToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_EMAIL);

    String setCookieHeader =
        verifyRegistrationRequest(mockMvc, verifyEmailToken.token())
            .andExpect(status().isNoContent())
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.SET_COOKIE);

    String trustedDeviceValue =
        extractCookieValue(setCookieHeader, TEST_TRUSTED_DEVICE_COOKIE_NAME);

    verifyRegistrationRequest(
            mockMvc,
            verifyEmailToken.token(),
            new Cookie(TEST_TRUSTED_DEVICE_COOKIE_NAME, trustedDeviceValue))
        .andExpect(status().isUnauthorized());

    UserEntity verifiedUser = userRepository.findById(user.getId()).orElseThrow();
    assertTrue(verifiedUser.isVerified());
    assertNull(verifiedUser.getVerificationTokenExpiresAt());
    assertEquals(1, trustedDeviceRepository.count());
  }

  @Test
  void verifyRegistrationReturnsUnauthorizedWhenTokenIsRegularAccessToken() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto accessToken = accessTokenCodec.generateToken(user, AccessTokenType.ACCESS);

    verifyRegistrationRequest(mockMvc, accessToken.token())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.UNAUTHORIZED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.UNAUTHORIZED.getDescription()));
  }

  @Test
  void verifyLoginDeviceReturnsNoContentAndCreatesTrustedDeviceWhenTokenIsValid() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto verifyLoginDeviceToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_LOGIN_DEVICE);

    verifyLoginDeviceRequest(mockMvc, verifyLoginDeviceToken.token())
        .andExpect(status().isNoContent())
        .andExpect(
            result ->
                assertTrue(
                    result
                        .getResponse()
                        .getHeader(HttpHeaders.SET_COOKIE)
                        .contains(TEST_TRUSTED_DEVICE_COOKIE_NAME + "=")));

    assertEquals(1, trustedDeviceRepository.count());
  }

  @Test
  void verifyLoginDeviceAllowsNextLoginFromTrustedDevice() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto verifyLoginDeviceToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_LOGIN_DEVICE);

    String setCookieHeader =
        verifyLoginDeviceRequest(mockMvc, verifyLoginDeviceToken.token())
            .andExpect(status().isNoContent())
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.SET_COOKIE);

    String trustedDeviceValue =
        extractCookieValue(setCookieHeader, TEST_TRUSTED_DEVICE_COOKIE_NAME);

    loginRequest(
            mockMvc,
            objectMapper,
            validLoginRequest,
            new Cookie(TEST_TRUSTED_DEVICE_COOKIE_NAME, trustedDeviceValue))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isString())
        .andExpect(jsonPath("$.refreshToken").isString());
  }

  @Test
  void verifyLoginDeviceTokenCannotBeReusedWhenCookieAlreadyExists() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto verifyLoginDeviceToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_LOGIN_DEVICE);

    String setCookieHeader =
        verifyLoginDeviceRequest(mockMvc, verifyLoginDeviceToken.token())
            .andExpect(status().isNoContent())
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.SET_COOKIE);

    String trustedDeviceValue =
        extractCookieValue(setCookieHeader, TEST_TRUSTED_DEVICE_COOKIE_NAME);

    verifyLoginDeviceRequest(
            mockMvc,
            verifyLoginDeviceToken.token(),
            new Cookie(TEST_TRUSTED_DEVICE_COOKIE_NAME, trustedDeviceValue))
        .andExpect(status().isUnauthorized());

    assertEquals(1, trustedDeviceRepository.count());
  }

  @Test
  void verifyLoginDeviceTokenCannotBeReusedAfterTrustedDeviceExpires() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto verifyLoginDeviceToken =
        accessTokenCodec.generateToken(user, AccessTokenType.VERIFY_LOGIN_DEVICE);

    String setCookieHeader =
        verifyLoginDeviceRequest(mockMvc, verifyLoginDeviceToken.token())
            .andExpect(status().isNoContent())
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.SET_COOKIE);

    String trustedDeviceValue =
        extractCookieValue(setCookieHeader, TEST_TRUSTED_DEVICE_COOKIE_NAME);
    var existingTrustedDevice = trustedDeviceRepository.findAll().getFirst();
    existingTrustedDevice.setExpiresAt(Instant.now().minusSeconds(5));
    trustedDeviceRepository.save(existingTrustedDevice);

    verifyLoginDeviceRequest(
            mockMvc,
            verifyLoginDeviceToken.token(),
            new Cookie(TEST_TRUSTED_DEVICE_COOKIE_NAME, trustedDeviceValue))
        .andExpect(status().isUnauthorized());

    assertEquals(1, trustedDeviceRepository.count());
  }

  @Test
  void verifyLoginDeviceReturnsUnauthorizedWhenTokenIsRegularAccessToken() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto accessToken = accessTokenCodec.generateToken(user, AccessTokenType.ACCESS);

    verifyLoginDeviceRequest(mockMvc, accessToken.token())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.UNAUTHORIZED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.UNAUTHORIZED.getDescription()));
  }

  @Test
  void registerReturnsConflictWhenEmailAlreadyExists() throws Exception {
    userRepository.save(existingEmailUser);
    double failureBefore = counterValue(meterRegistry, METRIC_AUTH_REGISTER_FAILURE);
    double conflictBefore = counterValue(meterRegistry, METRIC_AUTH_REGISTER_CONFLICT);

    registerRequest(mockMvc, objectMapper, conflictByEmailRequest)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.AUTH_REGISTRATION_CONFLICT.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.AUTH_REGISTRATION_CONFLICT.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_REGISTRATION_CONFLICT.getDescription()));

    assertEquals(failureBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REGISTER_FAILURE));
    assertEquals(conflictBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REGISTER_CONFLICT));
  }

  @Test
  void registerReturnsConflictWhenUsernameAlreadyExists() throws Exception {
    userRepository.save(existingUsernameUser);

    registerRequest(mockMvc, objectMapper, conflictByUsernameRequest)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.AUTH_REGISTRATION_CONFLICT.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.AUTH_REGISTRATION_CONFLICT.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_REGISTRATION_CONFLICT.getDescription()));
  }

  @Test
  void resendVerificationEmailReturnsNoContentWhenPreviousVerificationEmailIsStillAvailable()
      throws Exception {
    existingLoginUser.setVerified(false);
    existingLoginUser.setVerificationTokenExpiresAt(Instant.now().plusSeconds(300));
    userRepository.save(existingLoginUser);

    mockMvc
        .perform(
            post(AUTH_BASE_URL + "/resend-verification")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new ResendVerificationEmailRequestDto(existingLoginUser.getEmail()))))
        .andExpect(status().isNoContent());
  }

  @Test
  void resendVerificationEmailSendsNewEmailWhenPreviousVerificationTokenHasExpired()
      throws Exception {
    existingLoginUser.setVerified(false);
    existingLoginUser.setVerificationTokenExpiresAt(Instant.now().minusSeconds(5));
    UserEntity user = userRepository.save(existingLoginUser);

    mockMvc
        .perform(
            post(AUTH_BASE_URL + "/resend-verification")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new ResendVerificationEmailRequestDto(existingLoginUser.getEmail()))))
        .andExpect(status().isNoContent());

    ArgumentCaptor<EmailMessageDto> emailCaptor = ArgumentCaptor.forClass(EmailMessageDto.class);
    verify(emailSender).send(emailCaptor.capture());

    EmailMessageDto sentEmail = emailCaptor.getValue();
    assertEquals(existingLoginUser.getEmail(), sentEmail.to());
    assertTrue(sentEmail.html().contains("/auth" + TEST_VERIFY_REGISTRATION_PATH));

    UserEntity updatedUser = userRepository.findById(user.getId()).orElseThrow();
    assertNotNull(updatedUser.getVerificationTokenExpiresAt());
    assertTrue(updatedUser.getVerificationTokenExpiresAt().isAfter(Instant.now()));
  }

  @Test
  void resendVerificationEmailReturnsTooManyRequestsWhenRateLimitIsExceeded() throws Exception {
    ResendVerificationEmailRequestDto request =
        new ResendVerificationEmailRequestDto("missing@tychewealth.com");

    mockMvc
        .perform(
            post(AUTH_RESEND_VERIFICATION_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            post(AUTH_RESEND_VERIFICATION_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            post(AUTH_RESEND_VERIFICATION_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));
  }

  @Test
  void forgotPasswordReturnsNoContentWhenUserDoesNotExist() throws Exception {
    mockMvc
        .perform(
            post(AUTH_FORGOT_PASSWORD_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        new ForgotPasswordRequestDto("missing@tychewealth.com"))))
        .andExpect(status().isNoContent());
  }

  @Test
  void forgotPasswordReturnsTooManyRequestsWhenRateLimitIsExceeded() throws Exception {
    ForgotPasswordRequestDto request = new ForgotPasswordRequestDto("missing@tychewealth.com");

    mockMvc
        .perform(
            post(AUTH_FORGOT_PASSWORD_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            post(AUTH_FORGOT_PASSWORD_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            post(AUTH_FORGOT_PASSWORD_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));
  }

  @Test
  void resetPasswordReturnsTooManyRequestsAfterFiveRequests() throws Exception {
    ResetPasswordRequestDto request = new ResetPasswordRequestDto();
    request.setToken("invalid-token");
    request.setNewPassword("NewPassword123!");
    request.setConfirmNewPassword("NewPassword123!");
    String requestBody = objectMapper.writeValueAsString(request);

    for (int attempt = 0; attempt < 5; attempt++) {
      mockMvc
          .perform(
              post(AUTH_RESET_PASSWORD_URL)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(requestBody))
          .andExpect(status().isUnauthorized());
    }

    mockMvc
        .perform(
            post(AUTH_RESET_PASSWORD_URL)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));
  }

  @Test
  void registerReturnsTooManyRequestsWhenRateLimitIsExceeded() throws Exception {
    RegisterRequestDto invalidRegisterRequest = new RegisterRequestDto("", "", "short");
    double requestsBefore = counterValue(meterRegistry, METRIC_AUTH_REGISTER_REQUESTS);
    double rateLimitedBefore = counterValue(meterRegistry, METRIC_AUTH_REGISTER_RATE_LIMITED);

    registerRequest(mockMvc, objectMapper, invalidRegisterRequest)
        .andExpect(status().isBadRequest());

    registerRequest(mockMvc, objectMapper, invalidRegisterRequest)
        .andExpect(status().isBadRequest());

    registerRequest(mockMvc, objectMapper, invalidRegisterRequest)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));

    assertEquals(requestsBefore + 3, counterValue(meterRegistry, METRIC_AUTH_REGISTER_REQUESTS));
    assertEquals(
        rateLimitedBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REGISTER_RATE_LIMITED));
  }

  @ParameterizedTest
  @MethodSource("com.tychewealth.testdata.AuthTestData#invalidCreateRequests")
  void registerReturnsBadRequestForInvalidPayload(
      RegisterRequestDto invalidRequest, String expectedMessage) throws Exception {
    registerRequest(mockMvc, objectMapper, invalidRequest)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getType()))
        .andExpect(jsonPath("$.description").value(containsString(expectedMessage)));
  }

  @Test
  void loginReturnsTokenAndUserWhenCredentialsAreValid() throws Exception {
    UserEntity savedUser = userRepository.save(existingLoginUser);
    trustedDeviceCookie = seedTrustedDevice(trustedDeviceRepository, savedUser);
    double requestsBefore = counterValue(meterRegistry, METRIC_AUTH_LOGIN_REQUESTS);
    double successBefore = counterValue(meterRegistry, METRIC_AUTH_LOGIN_SUCCESS);

    loginRequest(mockMvc, objectMapper, validLoginRequest, trustedDeviceCookie)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tokenType").value(TOKEN_TYPE_BEARER))
        .andExpect(jsonPath("$.accessToken").isString())
        .andExpect(jsonPath("$.refreshToken").isString())
        .andExpect(jsonPath("$.expiresIn").isNumber())
        .andExpect(jsonPath("$.user." + FIELD_ID).isNumber())
        .andExpect(jsonPath("$.user." + FIELD_EMAIL).value(validRequest.getEmail()))
        .andExpect(jsonPath("$.user." + FIELD_USERNAME).value(validRequest.getUsername()))
        .andExpect(jsonPath("$.user.password").doesNotExist());

    assertEquals(requestsBefore + 1, counterValue(meterRegistry, METRIC_AUTH_LOGIN_REQUESTS));
    assertEquals(successBefore + 1, counterValue(meterRegistry, METRIC_AUTH_LOGIN_SUCCESS));
  }

  @Test
  void loginReturnsUnauthorizedWhenCredentialsAreInvalid() throws Exception {
    userRepository.save(existingLoginUser);
    double failureBefore = counterValue(meterRegistry, METRIC_AUTH_LOGIN_FAILURE);
    double invalidCredentialsBefore =
        counterValue(meterRegistry, METRIC_AUTH_LOGIN_INVALID_CREDENTIALS);

    LoginRequestDto invalidLoginRequest =
        new LoginRequestDto(validRequest.getEmail(), TEST_PASSWORD_INVALID);

    loginRequest(mockMvc, objectMapper, invalidLoginRequest)
        .andExpect(status().isUnauthorized())
        .andExpect(
            jsonPath("$.code").value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getCode()))
        .andExpect(
            jsonPath("$.type").value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getDescription()));

    assertEquals(failureBefore + 1, counterValue(meterRegistry, METRIC_AUTH_LOGIN_FAILURE));
    assertEquals(
        invalidCredentialsBefore + 1,
        counterValue(meterRegistry, METRIC_AUTH_LOGIN_INVALID_CREDENTIALS));
  }

  @Test
  void loginReturnsUnauthorizedWhenUserWasSoftDeleted() throws Exception {
    existingLoginUser.setDeletedAt(java.time.LocalDateTime.now());
    userRepository.save(existingLoginUser);

    loginRequest(mockMvc, objectMapper, validLoginRequest)
        .andExpect(status().isUnauthorized())
        .andExpect(
            jsonPath("$.code").value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getCode()))
        .andExpect(
            jsonPath("$.type").value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getDescription()));
  }

  @Test
  void loginReturnsUnauthorizedWhenUserIsNotVerified() throws Exception {
    existingLoginUser.setVerified(false);
    userRepository.save(existingLoginUser);

    loginRequest(mockMvc, objectMapper, validLoginRequest)
        .andExpect(status().isUnauthorized())
        .andExpect(
            jsonPath("$.code").value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getCode()))
        .andExpect(
            jsonPath("$.type").value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS.getDescription()));
  }

  @Test
  void loginSendsDeviceVerificationEmailWhenDeviceIsNotTrusted() throws Exception {
    userRepository.save(existingLoginUser);

    loginRequest(mockMvc, objectMapper, validLoginRequest)
        .andExpect(status().isForbidden())
        .andExpect(
            jsonPath("$.code")
                .value(ErrorDefinition.AUTH_LOGIN_DEVICE_VERIFICATION_REQUIRED.getCode()))
        .andExpect(
            jsonPath("$.type")
                .value(ErrorDefinition.AUTH_LOGIN_DEVICE_VERIFICATION_REQUIRED.getType()));

    verify(emailSender).send(org.mockito.ArgumentMatchers.any(EmailMessageDto.class));
  }

  @Test
  void loginWithExpiredTrustedDeviceMarksItRevokedAndSendsVerificationEmail() throws Exception {
    UserEntity savedUser = userRepository.saveAndFlush(existingLoginUser);
    Instant now = Instant.now();
    var expiredDevice =
        trustedDeviceRepository.saveAndFlush(
            buildTrustedDevice(
                "expired-trusted-device-for-login",
                savedUser,
                now.minusSeconds(1),
                now.minusSeconds(60)));

    loginRequest(mockMvc, objectMapper, validLoginRequest)
        .andExpect(status().isForbidden())
        .andExpect(
            jsonPath("$.code")
                .value(ErrorDefinition.AUTH_LOGIN_DEVICE_VERIFICATION_REQUIRED.getCode()));

    verify(emailSender).send(org.mockito.ArgumentMatchers.any(EmailMessageDto.class));
    assertNotNull(
        trustedDeviceRepository.findById(expiredDevice.getId()).orElseThrow().getRevokedAt());
  }

  @Test
  void loginDoesNotResendDeviceVerificationEmailWithinCooldown() throws Exception {
    userRepository.save(existingLoginUser);

    loginRequest(mockMvc, objectMapper, validLoginRequest).andExpect(status().isForbidden());
    loginRequest(mockMvc, objectMapper, validLoginRequest).andExpect(status().isForbidden());

    verify(emailSender, org.mockito.Mockito.times(1))
        .send(org.mockito.ArgumentMatchers.any(EmailMessageDto.class));
  }

  @Test
  void loginRetriesDeviceVerificationEmailWhenPreviousSendFails() throws Exception {
    userRepository.save(existingLoginUser);
    doThrow(new IllegalStateException("email send failed"))
        .when(emailSender)
        .send(org.mockito.ArgumentMatchers.any(EmailMessageDto.class));

    loginRequest(mockMvc, objectMapper, validLoginRequest)
        .andExpect(status().isInternalServerError());
    loginRequest(mockMvc, objectMapper, validLoginRequest)
        .andExpect(status().isInternalServerError());

    verify(emailSender, org.mockito.Mockito.times(2))
        .send(org.mockito.ArgumentMatchers.any(EmailMessageDto.class));
  }

  @Test
  void loginReturnsTooManyRequestsWhenRateLimitIsExceeded() throws Exception {
    userRepository.save(existingLoginUser);
    double requestsBefore = counterValue(meterRegistry, METRIC_AUTH_LOGIN_REQUESTS);
    double rateLimitedBefore = counterValue(meterRegistry, METRIC_AUTH_LOGIN_RATE_LIMITED);

    LoginRequestDto invalidLoginRequest =
        new LoginRequestDto(validRequest.getEmail(), TEST_PASSWORD_INVALID);

    loginRequest(mockMvc, objectMapper, invalidLoginRequest).andExpect(status().isUnauthorized());

    loginRequest(mockMvc, objectMapper, invalidLoginRequest).andExpect(status().isUnauthorized());

    loginRequest(mockMvc, objectMapper, invalidLoginRequest)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));

    assertEquals(requestsBefore + 3, counterValue(meterRegistry, METRIC_AUTH_LOGIN_REQUESTS));
    assertEquals(
        rateLimitedBefore + 1, counterValue(meterRegistry, METRIC_AUTH_LOGIN_RATE_LIMITED));
  }

  @Test
  void verifyLoginDeviceReturnsTooManyRequestsWhenRateLimitIsExceeded() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    AuthTokenDto accessToken = accessTokenCodec.generateToken(user, AccessTokenType.ACCESS);

    verifyLoginDeviceRequest(mockMvc, accessToken.token()).andExpect(status().isUnauthorized());
    verifyLoginDeviceRequest(mockMvc, accessToken.token()).andExpect(status().isUnauthorized());

    verifyLoginDeviceRequest(mockMvc, accessToken.token())
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));
  }

  @Test
  void secondLoginRevokesPreviousRefreshToken() throws Exception {
    UserEntity savedUser = userRepository.save(existingLoginUser);
    trustedDeviceCookie = seedTrustedDevice(trustedDeviceRepository, savedUser);

    LoginResponseDto firstLoginResponse =
        login(mockMvc, objectMapper, validLoginRequest, trustedDeviceCookie);
    LoginResponseDto secondLoginResponse =
        login(mockMvc, objectMapper, validLoginRequest, trustedDeviceCookie);
    assertNotEquals(firstLoginResponse.getRefreshToken(), secondLoginResponse.getRefreshToken());

    refresh(mockMvc, objectMapper, firstLoginResponse.getRefreshToken())
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getType()));

    refresh(mockMvc, objectMapper, secondLoginResponse.getRefreshToken())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.refreshToken").isString());
  }

  @Test
  void loginRenewsTrustedDeviceExpiryAndCookieForThirtyDays() throws Exception {
    UserEntity savedUser = userRepository.saveAndFlush(existingLoginUser);
    Cookie cookie = seedTrustedDevice(trustedDeviceRepository, savedUser);
    trustedDeviceRepository.flush();
    TrustedDeviceEntity deviceBeforeLogin = trustedDeviceRepository.findAll().getFirst();

    loginRequest(mockMvc, objectMapper, validLoginRequest, cookie)
        .andExpect(status().isOk())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                .string(HttpHeaders.SET_COOKIE, containsString("Max-Age=2592000")))
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                .string(HttpHeaders.SET_COOKIE, containsString(cookie.getValue())));

    TrustedDeviceEntity renewedDevice =
        trustedDeviceRepository.findById(deviceBeforeLogin.getId()).orElseThrow();
    assertTrue(renewedDevice.getLastUsedAt().isAfter(deviceBeforeLogin.getLastUsedAt()));
    assertTrue(renewedDevice.getExpiresAt().isBefore(deviceBeforeLogin.getExpiresAt()));
    Duration actualLifetime =
        Duration.between(renewedDevice.getLastUsedAt(), renewedDevice.getExpiresAt());
    assertTrue(actualLifetime.compareTo(Duration.ofDays(30).minusMillis(1)) >= 0);
    assertTrue(actualLifetime.compareTo(Duration.ofDays(30).plusMillis(1)) <= 0);
  }

  @ParameterizedTest
  @MethodSource("com.tychewealth.testdata.AuthTestData#invalidLoginRequests")
  void loginReturnsBadRequestForInvalidPayload(
      LoginRequestDto invalidRequest, String expectedMessage) throws Exception {
    loginRequest(mockMvc, objectMapper, invalidRequest)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getType()))
        .andExpect(jsonPath("$.description").value(containsString(expectedMessage)));
  }

  @Test
  void refreshRotatesTokensWhenRefreshTokenIsValid() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    String previousTokenValue = TEST_REFRESH_TOKEN_EXISTING;
    RefreshTokenEntity previousToken =
        refreshTokenRepository.save(
            buildRefreshToken(previousTokenValue, user, Instant.now().plusSeconds(3600), false));

    String responseBody =
        refresh(mockMvc, objectMapper, previousTokenValue)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value(TOKEN_TYPE_BEARER))
            .andExpect(jsonPath("$.accessToken").isString())
            .andExpect(jsonPath("$.expiresIn").isNumber())
            .andExpect(jsonPath("$.refreshToken").isString())
            .andReturn()
            .getResponse()
            .getContentAsString();

    RefreshTokenResponseDto refreshResponse =
        objectMapper.readValue(responseBody, RefreshTokenResponseDto.class);
    RefreshTokenEntity newRefreshToken =
        refreshTokenRepository
            .findByToken(
                hmacSha256Hex(refreshResponse.getRefreshToken(), TEST_REFRESH_TOKEN_PEPPER))
            .orElseThrow();

    assertNotEquals(previousTokenValue, refreshResponse.getRefreshToken());
    assertNotNull(newRefreshToken);
    assertFalse(newRefreshToken.isRevoked());
    assertTrue(
        refreshTokenRepository
            .findByToken(hmacSha256Hex(previousTokenValue, TEST_REFRESH_TOKEN_PEPPER))
            .orElseThrow()
            .isRevoked());
    assertEquals(previousToken.getUser().getId(), newRefreshToken.getUser().getId());
  }

  @Test
  void refreshReturnsUnauthorizedWhenRefreshTokenDoesNotExist() throws Exception {
    refresh(mockMvc, objectMapper, TEST_REFRESH_TOKEN_MISSING)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getDescription()));
  }

  @Test
  void refreshReturnsUnauthorizedWhenRefreshTokenIsRevoked() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    refreshTokenRepository.save(
        buildRefreshToken(TEST_REFRESH_TOKEN_REVOKED, user, Instant.now().plusSeconds(3600), true));

    refresh(mockMvc, objectMapper, TEST_REFRESH_TOKEN_REVOKED)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getDescription()));
  }

  @Test
  void refreshReturnsUnauthorizedWhenRefreshTokenIsExpired() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    refreshTokenRepository.save(
        buildRefreshToken(TEST_REFRESH_TOKEN_EXPIRED, user, Instant.now().minusSeconds(5), false));

    refresh(mockMvc, objectMapper, TEST_REFRESH_TOKEN_EXPIRED)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getDescription()));
  }

  @Test
  void refreshReturnsBadRequestWhenPayloadIsInvalid() throws Exception {
    refresh(mockMvc, objectMapper, " ")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getType()));
  }

  @Test
  void refreshReturnsBadRequestWhenRequestBodyIsEmpty() throws Exception {
    mockMvc
        .perform(post(AUTH_REFRESH_URL).contentType(MediaType.APPLICATION_JSON).content(""))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_BAD_REQUEST.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_BAD_REQUEST.getType()));
  }

  @Test
  void refreshRecordsRequestSuccessAndTokenLifecycleMetrics() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    String previousTokenValue = TEST_REFRESH_TOKEN_METRICS;
    refreshTokenRepository.save(
        buildRefreshToken(previousTokenValue, user, Instant.now().plusSeconds(3600), false));

    double requestsBefore = counterValue(meterRegistry, METRIC_AUTH_REFRESH_REQUESTS);
    double successBefore = counterValue(meterRegistry, METRIC_AUTH_REFRESH_SUCCESS);
    double issuedBefore = counterValue(meterRegistry, METRIC_AUTH_REFRESH_TOKEN_ISSUED);
    double revokedBefore = counterValue(meterRegistry, METRIC_AUTH_REFRESH_TOKEN_REVOKED);

    refresh(mockMvc, objectMapper, previousTokenValue).andExpect(status().isOk());

    assertEquals(requestsBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REFRESH_REQUESTS));
    assertEquals(successBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REFRESH_SUCCESS));
    assertEquals(issuedBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REFRESH_TOKEN_ISSUED));
    assertEquals(revokedBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REFRESH_TOKEN_REVOKED));
  }

  @Test
  void refreshReturnsTooManyRequestsWhenRateLimitIsExceeded() throws Exception {
    double requestsBefore = counterValue(meterRegistry, METRIC_AUTH_REFRESH_REQUESTS);
    double rateLimitedBefore = counterValue(meterRegistry, METRIC_AUTH_REFRESH_RATE_LIMITED);

    refresh(mockMvc, objectMapper, TEST_REFRESH_TOKEN_MISSING).andExpect(status().isUnauthorized());

    refresh(mockMvc, objectMapper, TEST_REFRESH_TOKEN_MISSING).andExpect(status().isUnauthorized());

    refresh(mockMvc, objectMapper, TEST_REFRESH_TOKEN_MISSING)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));

    assertEquals(requestsBefore + 3, counterValue(meterRegistry, METRIC_AUTH_REFRESH_REQUESTS));
    assertEquals(
        rateLimitedBefore + 1, counterValue(meterRegistry, METRIC_AUTH_REFRESH_RATE_LIMITED));
  }

  @Test
  void logoutRevokesRefreshTokenWhenTokenIsValid() throws Exception {
    UserEntity user = userRepository.save(existingLoginUser);
    refreshTokenRepository.save(
        buildRefreshToken(
            TEST_REFRESH_TOKEN_EXISTING, user, Instant.now().plusSeconds(3600), false));

    logout(mockMvc, objectMapper, TEST_REFRESH_TOKEN_EXISTING).andExpect(status().isNoContent());

    assertTrue(
        refreshTokenRepository
            .findByToken(hmacSha256Hex(TEST_REFRESH_TOKEN_EXISTING, TEST_REFRESH_TOKEN_PEPPER))
            .orElseThrow()
            .isRevoked());
  }

  @Test
  void logoutReturnsUnauthorizedWhenRefreshTokenDoesNotExist() throws Exception {
    logout(mockMvc, objectMapper, TEST_REFRESH_TOKEN_MISSING)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.AUTH_REFRESH_TOKEN_INVALID.getDescription()));
  }

  @Test
  void logoutReturnsBadRequestWhenPayloadIsInvalid() throws Exception {
    logout(mockMvc, objectMapper, " ")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getType()));
  }

  private String extractVerificationToken(String html) {
    Matcher matcher = VERIFY_REGISTRATION_TOKEN_PATTERN.matcher(html);
    assertTrue(matcher.find());
    return matcher.group(1);
  }

  private String extractCookieValue(String setCookieHeader, String cookieName) {
    Pattern cookiePattern = Pattern.compile(cookieName + "=([^;]+)");
    Matcher matcher = cookiePattern.matcher(setCookieHeader);
    assertTrue(matcher.find());
    return matcher.group(1);
  }
}
