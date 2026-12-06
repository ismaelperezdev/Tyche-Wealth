package com.tychewealth.controller;

import static com.tychewealth.constants.ApiConstants.USER_ME_PASSWORD_URL;
import static com.tychewealth.constants.ApiConstants.USER_ME_TRUSTED_DEVICES_URL;
import static com.tychewealth.constants.ApiConstants.USER_ME_URL;
import static com.tychewealth.constants.AuthConstants.AUTHORIZATION_HEADER;
import static com.tychewealth.constants.AuthConstants.TOKEN_TYPE_BEARER_PREFIX;
import static com.tychewealth.constants.CommonConstants.FIELD_EMAIL;
import static com.tychewealth.constants.CommonConstants.FIELD_ID;
import static com.tychewealth.constants.CommonConstants.FIELD_USERNAME;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_CURRENT_PASSWORD_INVALID;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_DELETE_REQUESTS;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_DELETE_SUCCESS;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_NEW_PASSWORD_REUSED;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_NOT_FOUND;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_RETRIEVE_REQUESTS;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_RETRIEVE_SUCCESS;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_UNAUTHORIZED;
import static com.tychewealth.constants.MetricConstants.METRIC_USER_USERNAME_CONFLICT;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_LAURA;
import static com.tychewealth.constants.TestConstants.TEST_OCCUPIED_USERNAME;
import static com.tychewealth.constants.TestConstants.TEST_OTHER_EMAIL;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_CONFIRM_MISMATCH;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_INVALID;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_NEW_VALID;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_VALID;
import static com.tychewealth.constants.TestConstants.TEST_REFRESH_TOKEN_PEPPER;
import static com.tychewealth.constants.TestConstants.TEST_UPDATE_USERNAME_REQUEST;
import static com.tychewealth.constants.TestConstants.TEST_USERNAME_LAURA;
import static com.tychewealth.constants.ValidationConstants.NEW_PASSWORD_AND_CONFIRM_MUST_MATCH;
import static com.tychewealth.testdata.EntityBuilder.buildRefreshToken;
import static com.tychewealth.testdata.EntityBuilder.buildTrustedDevice;
import static com.tychewealth.testdata.EntityBuilder.buildUser;
import static com.tychewealth.testhelper.MetricsTestHelper.counterValue;
import static com.tychewealth.testhelper.UserTestHelper.createAccessToken;
import static com.tychewealth.testhelper.UserTestHelper.deleteRequest;
import static com.tychewealth.testhelper.UserTestHelper.deleteRequestUnauthorized;
import static com.tychewealth.testhelper.UserTestHelper.passwordUpdateRequestBody;
import static com.tychewealth.testhelper.UserTestHelper.retrieveRequest;
import static com.tychewealth.testhelper.UserTestHelper.retrieveRequestUnauthorized;
import static com.tychewealth.testhelper.UserTestHelper.updatePasswordRequest;
import static com.tychewealth.testhelper.UserTestHelper.updatePasswordRequestUnauthorized;
import static com.tychewealth.testhelper.UserTestHelper.updateRequest;
import static com.tychewealth.testhelper.UserTestHelper.updateRequestUnauthorized;
import static com.tychewealth.utils.Utils.hmacSha256Hex;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.config.UserIntegrationTestConfig;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.repository.RefreshTokenRepository;
import com.tychewealth.repository.TrustedDeviceRepository;
import com.tychewealth.repository.UserRepository;
import com.tychewealth.service.token.AccessTokenCodec;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = UserIntegrationTestConfig.class)
@ContextConfiguration(initializers = UserIntegrationTestConfig.Initializer.class)
@AutoConfigureMockMvc
class UserApiControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private MeterRegistry meterRegistry;
  @Autowired private RefreshTokenRepository refreshTokenRepository;
  @Autowired private TrustedDeviceRepository trustedDeviceRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private AccessTokenCodec accessTokenCodec;
  @Autowired private PasswordEncoder passwordEncoder;

  private UserEntity existingUser;

  @BeforeEach
  void setUp() {
    refreshTokenRepository.deleteAll();
    trustedDeviceRepository.deleteAll();
    userRepository.deleteAll();
    existingUser =
        buildUser(
            TEST_EMAIL_LAURA, TEST_USERNAME_LAURA, passwordEncoder.encode(TEST_PASSWORD_VALID));
    existingUser.setVerified(true);
  }

  @Test
  void retrieveTrustedDevicesReturnsOnlyActiveDevicesForAuthenticatedUserWithoutTokenData()
      throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    UserEntity otherUser =
        buildUser(
            TEST_OTHER_EMAIL, TEST_OCCUPIED_USERNAME, passwordEncoder.encode(TEST_PASSWORD_VALID));
    otherUser.setVerified(true);
    otherUser = userRepository.saveAndFlush(otherUser);
    Instant now = Instant.now();
    var ownDevice =
        trustedDeviceRepository.saveAndFlush(
            buildTrustedDevice("own-device-token", saved, now.plusSeconds(3600), now));
    trustedDeviceRepository.saveAndFlush(
        buildTrustedDevice("expired-device-token", saved, now.minusSeconds(1), now));
    trustedDeviceRepository.saveAndFlush(
        buildTrustedDevice("other-user-device-token", otherUser, now.plusSeconds(3600), now));
    String accessToken = createAccessToken(accessTokenCodec, saved);

    mockMvc
        .perform(
            get(USER_ME_TRUSTED_DEVICES_URL)
                .header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(ownDevice.getId()))
        .andExpect(jsonPath("$[0].createdAt").exists())
        .andExpect(jsonPath("$[0].lastUsedAt").exists())
        .andExpect(jsonPath("$[0].expiresAt").exists())
        .andExpect(jsonPath("$[1]").doesNotExist())
        .andExpect(jsonPath("$[0].tokenHash").doesNotExist());
  }

  @Test
  void retrieveTrustedDevicesReturnsUnauthorizedWhenUserIsNotAuthenticated() throws Exception {
    mockMvc
        .perform(get(USER_ME_TRUSTED_DEVICES_URL))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()));
  }

  @Test
  void deleteTrustedDeviceRevokesOwnedDeviceAndExpiresCurrentDeviceCookie() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    var device =
        trustedDeviceRepository.saveAndFlush(
            buildTrustedDevice(
                "current-browser-token", saved, Instant.now().plusSeconds(3600), Instant.now()));
    String accessToken = createAccessToken(accessTokenCodec, saved);

    mockMvc
        .perform(
            delete(USER_ME_TRUSTED_DEVICES_URL + "/" + device.getId())
                .header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + accessToken)
                .cookie(new Cookie("trusted_device", "current-browser-token")))
        .andExpect(status().isNoContent())
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                .string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

    var revokedDevice = trustedDeviceRepository.findById(device.getId()).orElseThrow();
    assertNotNull(revokedDevice.getRevokedAt());
  }

  @Test
  void deleteTrustedDeviceReturnsNotFoundForAnotherUsersDevice() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    UserEntity otherUser =
        buildUser(
            TEST_OTHER_EMAIL, TEST_OCCUPIED_USERNAME, passwordEncoder.encode(TEST_PASSWORD_VALID));
    otherUser.setVerified(true);
    otherUser = userRepository.saveAndFlush(otherUser);
    var otherDevice =
        trustedDeviceRepository.saveAndFlush(
            buildTrustedDevice(
                "other-user-device-token",
                otherUser,
                Instant.now().plusSeconds(3600),
                Instant.now()));
    String accessToken = createAccessToken(accessTokenCodec, saved);

    mockMvc
        .perform(
            delete(USER_ME_TRUSTED_DEVICES_URL + "/" + otherDevice.getId())
                .header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + accessToken))
        .andExpect(status().isNoContent());

    assertNull(trustedDeviceRepository.findById(otherDevice.getId()).orElseThrow().getRevokedAt());
  }

  @Test
  void retrieveReturnsUserWhenUserExists() throws Exception {
    UserEntity saved = userRepository.save(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);
    double requestsBefore = counterValue(meterRegistry, METRIC_USER_RETRIEVE_REQUESTS);
    double successBefore = counterValue(meterRegistry, METRIC_USER_RETRIEVE_SUCCESS);

    retrieveRequest(mockMvc, accessToken)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$." + FIELD_ID).value(saved.getId()))
        .andExpect(jsonPath("$." + FIELD_EMAIL).value(saved.getEmail()))
        .andExpect(jsonPath("$." + FIELD_USERNAME).value(saved.getUsername()))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.password").doesNotExist());

    assertEquals(requestsBefore + 1, counterValue(meterRegistry, METRIC_USER_RETRIEVE_REQUESTS));
    assertEquals(successBefore + 1, counterValue(meterRegistry, METRIC_USER_RETRIEVE_SUCCESS));
  }

  @Test
  void retrieveReturnsUnauthorizedWhenUserIsNotAuthenticated() throws Exception {
    retrieveRequestUnauthorized(mockMvc)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.UNAUTHORIZED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.UNAUTHORIZED.getDescription()));
  }

  @Test
  void retrieveAcceptsLowercaseBearerScheme() throws Exception {
    UserEntity saved = userRepository.save(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);

    mockMvc
        .perform(get(USER_ME_URL).header(AUTHORIZATION_HEADER, "bearer " + accessToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$." + FIELD_ID).value(saved.getId()));
  }

  @Test
  void retrieveReturnsUnauthorizedWhenAuthorizationSchemeIsInvalid() throws Exception {
    mockMvc
        .perform(get(USER_ME_URL).header(AUTHORIZATION_HEADER, "basic token"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.UNAUTHORIZED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.UNAUTHORIZED.getDescription()));
  }

  @Test
  void updateChangesUsernameWhenUserIsAuthenticated() throws Exception {
    UserEntity saved = userRepository.save(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);
    String normalizedUsername = TEST_UPDATE_USERNAME_REQUEST.toLowerCase(Locale.ROOT);

    updateRequest(mockMvc, objectMapper, accessToken, TEST_UPDATE_USERNAME_REQUEST)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$." + FIELD_ID).value(saved.getId()))
        .andExpect(jsonPath("$." + FIELD_EMAIL).value(saved.getEmail()))
        .andExpect(jsonPath("$." + FIELD_USERNAME).value(normalizedUsername));

    UserEntity updatedUser = userRepository.findById(saved.getId()).orElseThrow();
    assertEquals(normalizedUsername, updatedUser.getUsername());
  }

  @Test
  void updateReturnsUnauthorizedWhenUserIsNotAuthenticated() throws Exception {
    double unauthorizedBefore = counterValue(meterRegistry, METRIC_USER_UNAUTHORIZED);
    String normalizedUsername = TEST_UPDATE_USERNAME_REQUEST.toLowerCase(Locale.ROOT);

    updateRequestUnauthorized(mockMvc, objectMapper, normalizedUsername)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.UNAUTHORIZED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.UNAUTHORIZED.getDescription()));

    assertEquals(unauthorizedBefore + 1, counterValue(meterRegistry, METRIC_USER_UNAUTHORIZED));
  }

  @ParameterizedTest
  @MethodSource("com.tychewealth.testdata.UserTestData#invalidUpdateRequests")
  void updateReturnsBadRequestForInvalidPayload(String requestBody, String expectedMessage)
      throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);

    mockMvc
        .perform(
            patch(USER_ME_URL)
                .header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getType()))
        .andExpect(jsonPath("$.description").value(containsString(expectedMessage)));
  }

  @Test
  void updateReturnsNotFoundWhenAuthenticatedUserWasSoftDeleted() throws Exception {
    UserEntity saved = userRepository.save(existingUser);
    saved.setDeletedAt(java.time.LocalDateTime.now());
    userRepository.save(saved);
    String accessToken = createAccessToken(accessTokenCodec, saved);
    double notFoundBefore = counterValue(meterRegistry, METRIC_USER_NOT_FOUND);
    String normalizedUsername = TEST_UPDATE_USERNAME_REQUEST.toLowerCase(Locale.ROOT);

    updateRequest(mockMvc, objectMapper, accessToken, normalizedUsername)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.USER_NOT_FOUND.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.USER_NOT_FOUND.getType()))
        .andExpect(
            jsonPath("$.description").value(ErrorDefinition.USER_NOT_FOUND.getDescription()));

    assertEquals(notFoundBefore + 1, counterValue(meterRegistry, METRIC_USER_NOT_FOUND));
  }

  @Test
  void updateReturnsConflictWhenUsernameAlreadyExists() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    UserEntity anotherUser =
        buildUser(
            TEST_OTHER_EMAIL, TEST_OCCUPIED_USERNAME, passwordEncoder.encode(TEST_PASSWORD_VALID));
    anotherUser.setVerified(true);
    userRepository.saveAndFlush(anotherUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);
    double conflictBefore = counterValue(meterRegistry, METRIC_USER_USERNAME_CONFLICT);

    updateRequest(mockMvc, objectMapper, accessToken, TEST_OCCUPIED_USERNAME)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.USER_USERNAME_CONFLICT.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.USER_USERNAME_CONFLICT.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.USER_USERNAME_CONFLICT.getDescription()));

    assertEquals(conflictBefore + 1, counterValue(meterRegistry, METRIC_USER_USERNAME_CONFLICT));
  }

  @Test
  void updatePasswordChangesPasswordAndRevokesActiveRefreshTokens() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    String refreshTokenValue = "user-password-change-token";
    refreshTokenRepository.saveAndFlush(
        buildRefreshToken(refreshTokenValue, saved, Instant.now().plusSeconds(300), false));
    String accessToken = createAccessToken(accessTokenCodec, saved);

    updatePasswordRequest(
            mockMvc,
            accessToken,
            TEST_PASSWORD_VALID,
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID)
        .andExpect(status().isNoContent());

    UserEntity updatedUser = userRepository.findById(saved.getId()).orElseThrow();
    assertTrue(passwordEncoder.matches(TEST_PASSWORD_NEW_VALID, updatedUser.getPassword()));
    assertTrue(
        refreshTokenRepository
            .findByToken(hmacSha256Hex(refreshTokenValue, TEST_REFRESH_TOKEN_PEPPER))
            .orElseThrow()
            .isRevoked());
  }

  @Test
  void updatePasswordReturnsUnauthorizedWhenUserIsNotAuthenticated() throws Exception {
    updatePasswordRequestUnauthorized(
            mockMvc, TEST_PASSWORD_VALID, TEST_PASSWORD_NEW_VALID, TEST_PASSWORD_NEW_VALID)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.UNAUTHORIZED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.UNAUTHORIZED.getDescription()));
  }

  @ParameterizedTest
  @MethodSource("com.tychewealth.testdata.UserTestData#invalidPasswordUpdateRequests")
  void updatePasswordReturnsBadRequestForInvalidPayload(String requestBody, String expectedMessage)
      throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);

    mockMvc
        .perform(
            patch(USER_ME_PASSWORD_URL)
                .header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getType()))
        .andExpect(jsonPath("$.description").value(containsString(expectedMessage)));
  }

  @Test
  void updatePasswordReturnsCleanValidationMessageWhenConfirmationDoesNotMatch() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);

    mockMvc
        .perform(
            patch(USER_ME_PASSWORD_URL)
                .header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    passwordUpdateRequestBody(
                        TEST_PASSWORD_VALID,
                        TEST_PASSWORD_NEW_VALID,
                        TEST_PASSWORD_CONFIRM_MISMATCH)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.GENERIC_VALIDATION_ERROR.getType()))
        .andExpect(jsonPath("$.description").value(NEW_PASSWORD_AND_CONFIRM_MUST_MATCH));
  }

  @Test
  void updatePasswordReturnsUnauthorizedWhenCurrentPasswordIsInvalid() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);
    double invalidCurrentPasswordBefore =
        counterValue(meterRegistry, METRIC_USER_CURRENT_PASSWORD_INVALID);

    updatePasswordRequest(
            mockMvc,
            accessToken,
            TEST_PASSWORD_INVALID,
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID)
        .andExpect(status().isUnauthorized())
        .andExpect(
            jsonPath("$.code").value(ErrorDefinition.USER_CURRENT_PASSWORD_INVALID.getCode()))
        .andExpect(
            jsonPath("$.type").value(ErrorDefinition.USER_CURRENT_PASSWORD_INVALID.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.USER_CURRENT_PASSWORD_INVALID.getDescription()));

    assertEquals(
        invalidCurrentPasswordBefore + 1,
        counterValue(meterRegistry, METRIC_USER_CURRENT_PASSWORD_INVALID));
  }

  @Test
  void updatePasswordReturnsNotFoundWhenAuthenticatedUserWasSoftDeleted() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    saved.setDeletedAt(java.time.LocalDateTime.now());
    userRepository.saveAndFlush(saved);
    String accessToken = createAccessToken(accessTokenCodec, saved);

    updatePasswordRequest(
            mockMvc,
            accessToken,
            TEST_PASSWORD_VALID,
            TEST_PASSWORD_NEW_VALID,
            TEST_PASSWORD_NEW_VALID)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.USER_NOT_FOUND.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.USER_NOT_FOUND.getType()))
        .andExpect(
            jsonPath("$.description").value(ErrorDefinition.USER_NOT_FOUND.getDescription()));
  }

  @Test
  void updatePasswordReturnsBadRequestWhenNewPasswordMatchesCurrentPassword() throws Exception {
    UserEntity saved = userRepository.saveAndFlush(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);
    double reusedBefore = counterValue(meterRegistry, METRIC_USER_NEW_PASSWORD_REUSED);

    updatePasswordRequest(
            mockMvc, accessToken, TEST_PASSWORD_VALID, TEST_PASSWORD_VALID, TEST_PASSWORD_VALID)
        .andExpect(status().isBadRequest())
        .andExpect(
            jsonPath("$.code").value(ErrorDefinition.USER_NEW_PASSWORD_MUST_BE_DIFFERENT.getCode()))
        .andExpect(
            jsonPath("$.type").value(ErrorDefinition.USER_NEW_PASSWORD_MUST_BE_DIFFERENT.getType()))
        .andExpect(
            jsonPath("$.description")
                .value(ErrorDefinition.USER_NEW_PASSWORD_MUST_BE_DIFFERENT.getDescription()));

    assertEquals(reusedBefore + 1, counterValue(meterRegistry, METRIC_USER_NEW_PASSWORD_REUSED));
  }

  @Test
  void deleteSoftDeletesUserWhenUserIsAuthenticated() throws Exception {
    UserEntity saved = userRepository.save(existingUser);
    String accessToken = createAccessToken(accessTokenCodec, saved);
    double requestsBefore = counterValue(meterRegistry, METRIC_USER_DELETE_REQUESTS);
    double successBefore = counterValue(meterRegistry, METRIC_USER_DELETE_SUCCESS);

    deleteRequest(mockMvc, accessToken).andExpect(status().isNoContent());

    UserEntity deletedUser = userRepository.findById(saved.getId()).orElseThrow();
    assertNotNull(deletedUser.getDeletedAt());
    assertTrue(userRepository.findByIdAndDeletedAtIsNull(saved.getId()).isEmpty());
    assertEquals(requestsBefore + 1, counterValue(meterRegistry, METRIC_USER_DELETE_REQUESTS));
    assertEquals(successBefore + 1, counterValue(meterRegistry, METRIC_USER_DELETE_SUCCESS));
  }

  @Test
  void deleteReturnsUnauthorizedWhenUserIsNotAuthenticated() throws Exception {
    deleteRequestUnauthorized(mockMvc)
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.UNAUTHORIZED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.UNAUTHORIZED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.UNAUTHORIZED.getDescription()));
  }

  @Test
  void deleteReturnsNotFoundWhenAuthenticatedUserWasSoftDeleted() throws Exception {
    UserEntity saved = userRepository.save(existingUser);
    saved.setDeletedAt(java.time.LocalDateTime.now());
    userRepository.save(saved);
    String accessToken = createAccessToken(accessTokenCodec, saved);

    deleteRequest(mockMvc, accessToken)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.USER_NOT_FOUND.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.USER_NOT_FOUND.getType()))
        .andExpect(
            jsonPath("$.description").value(ErrorDefinition.USER_NOT_FOUND.getDescription()));
  }
}
