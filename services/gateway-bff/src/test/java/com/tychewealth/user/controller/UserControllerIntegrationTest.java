package com.tychewealth.user.controller;

import static com.tychewealth.constants.AuthApiTestConstants.TEST_EMAIL;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_USERNAME;
import static com.tychewealth.constants.UserApiTestConstants.TEST_CURRENT_PASSWORD;
import static com.tychewealth.constants.UserApiTestConstants.TEST_TRUSTED_DEVICE_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_PASSWORD;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_REFRESH_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_UPDATED_USERNAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.config.BffSecurityConfiguration;
import com.tychewealth.shared.error.handler.ErrorDefinition;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.testconfig.BffMvcTestConfiguration;
import com.tychewealth.user.controller.impl.UserApiController;
import com.tychewealth.user.mapper.UserMapper;
import com.tychewealth.userclient.UserClient;
import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.userclient.dto.user.response.TrustedDeviceResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mapstruct.factory.Mappers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

@SpringBootTest(
    classes = {
      BffSecurityConfiguration.class,
      ErrorHandler.class,
      UserApiController.class,
      com.tychewealth.user.service.impl.BffUserServiceImpl.class,
      BffMvcTestConfiguration.class,
      UserControllerIntegrationTest.MapperConfiguration.class
    },
    properties = "server.servlet.session.cookie.secure=true")
@AutoConfigureMockMvc
class UserControllerIntegrationTest {
  private static final String ME = "/api/user/me";
  private static final String DEVICES = ME + "/trusted-devices";
  private static final String PASSWORD = ME + "/password";
  private static final String DEVICE_COOKIE_NAME = "trusted_device";
  private static final String DEVICE_REVOCATION_COOKIE =
      "trusted_device=; Path=/; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Secure; HttpOnly; SameSite=Lax";

  @Autowired private MockMvc mockMvc;
  @Autowired private BffSessionLifetime sessionLifetime;
  @MockitoBean private UserClient userClient;

  @TestConfiguration(proxyBeanMethods = false)
  static class MapperConfiguration {
    @Bean
    UserMapper userMapper() {
      return Mappers.getMapper(UserMapper.class);
    }
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void retrieveUserReturnsOnlyPublicProfileWithoutCaching() throws Exception {
    when(userClient.retrieveUser(TEST_USER_ACCESS_TOKEN)).thenReturn(ResponseEntity.ok(profile()));

    mockMvc
        .perform(get(ME).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.id").value(1))
        .andExpect(jsonPath("$.email").value(TEST_EMAIL))
        .andExpect(jsonPath("$.username").value(TEST_USERNAME))
        .andExpect(jsonPath("$.createdAt").exists())
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(jsonPath("$.refreshToken").doesNotExist());

    verify(userClient).retrieveUser(TEST_USER_ACCESS_TOKEN);
  }

  @Test
  void retrieveTrustedDevicesReturnsMappedDevicesWithoutSecretsOrCaching() throws Exception {
    when(userClient.retrieveTrustedDevices(TEST_USER_ACCESS_TOKEN))
        .thenReturn(
            ResponseEntity.ok(
                List.of(
                    new TrustedDeviceResponseDto(
                        7L,
                        Instant.parse("2026-01-01T00:00:00Z"),
                        null,
                        Instant.parse("2027-01-01T00:00:00Z")))));

    mockMvc
        .perform(get(DEVICES).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].id").value(7))
        .andExpect(jsonPath("$[0].createdAt").exists())
        .andExpect(jsonPath("$[0].expiresAt").exists())
        .andExpect(jsonPath("$[0].token").doesNotExist());

    verify(userClient).retrieveTrustedDevices(TEST_USER_ACCESS_TOKEN);
  }

  @Test
  void retrieveTrustedDevicesAllowsAnEmptyList() throws Exception {
    when(userClient.retrieveTrustedDevices(TEST_USER_ACCESS_TOKEN))
        .thenReturn(ResponseEntity.ok(List.of()));

    mockMvc
        .perform(get(DEVICES).session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(content().json("[]"));
  }

  @Test
  void updateUserMapsRequestAndResponseWithoutInvalidatingSession() throws Exception {
    var session = authenticatedSession();
    var update = new UserUpdateRequestDto(TEST_USER_UPDATED_USERNAME);
    var updated =
        new UserResponseDto(1L, TEST_EMAIL, TEST_USER_UPDATED_USERNAME, profile().createdAt());
    when(userClient.updateUser(TEST_USER_ACCESS_TOKEN, update))
        .thenReturn(ResponseEntity.ok(updated));

    mockMvc
        .perform(
            patch(ME)
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(resourceBody("user/update-profile-request.json")))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(jsonPath("$.username").value(TEST_USER_UPDATED_USERNAME))
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(jsonPath("$.refreshToken").doesNotExist());

    verify(userClient).updateUser(TEST_USER_ACCESS_TOKEN, update);
    assertThat(session.isInvalid()).isFalse();
  }

  @Test
  void updatePasswordInvalidatesSessionAndExpiresOnlyBffCookieAfterSuccess() throws Exception {
    var session = authenticatedSession();
    when(userClient.updatePassword(TEST_USER_ACCESS_TOKEN, passwordUpdate()))
        .thenReturn(ResponseEntity.noContent().build());

    var result =
        mockMvc
            .perform(
                patch(PASSWORD)
                    .session(session)
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(resourceBody("user/update-password-request.json")))
            .andExpect(status().isNoContent())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(content().string(""))
            .andReturn();

    verify(userClient).updatePassword(TEST_USER_ACCESS_TOKEN, passwordUpdate());
    assertThat(session.isInvalid()).isTrue();
    assertExpiredSessionCookie(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE));
  }

  @Test
  void deleteUserInvalidatesSessionAndExpiresOnlyBffCookieAfterSuccess() throws Exception {
    var session = authenticatedSession();
    when(userClient.deleteUser(TEST_USER_ACCESS_TOKEN))
        .thenReturn(ResponseEntity.noContent().build());

    var result =
        mockMvc
            .perform(delete(ME).session(session).with(csrf()))
            .andExpect(status().isNoContent())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(content().string(""))
            .andReturn();

    verify(userClient).deleteUser(TEST_USER_ACCESS_TOKEN);
    assertThat(session.isInvalid()).isTrue();
    assertExpiredSessionCookie(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE));
  }

  @Test
  void deleteTrustedDeviceForwardsOnlyTrustedCookieAndPreservesDownstreamSetCookie()
      throws Exception {
    var session = authenticatedSession();
    when(userClient.deleteTrustedDevice(TEST_USER_ACCESS_TOKEN, 7L, TEST_TRUSTED_DEVICE_TOKEN))
        .thenReturn(
            ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, DEVICE_REVOCATION_COOKIE)
                .build());

    mockMvc
        .perform(
            delete(DEVICES + "/7")
                .session(session)
                .with(csrf())
                .cookie(
                    new Cookie("unrelated", "ignored"),
                    new Cookie(DEVICE_COOKIE_NAME, TEST_TRUSTED_DEVICE_TOKEN)))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(cookie().value(DEVICE_COOKIE_NAME, ""))
        .andExpect(cookie().maxAge(DEVICE_COOKIE_NAME, 0))
        .andExpect(cookie().path(DEVICE_COOKIE_NAME, "/"))
        .andExpect(cookie().httpOnly(DEVICE_COOKIE_NAME, true))
        .andExpect(cookie().secure(DEVICE_COOKIE_NAME, true))
        .andExpect(
            header()
                .string(
                    HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("SameSite=Lax")))
        .andExpect(content().string(""));

    verify(userClient).deleteTrustedDevice(TEST_USER_ACCESS_TOKEN, 7L, TEST_TRUSTED_DEVICE_TOKEN);
    assertThat(session.isInvalid()).isFalse();
  }

  @Test
  void deleteTrustedDeviceWorksWithoutCookieAndDoesNotInventAResponseCookie() throws Exception {
    var session = authenticatedSession();
    when(userClient.deleteTrustedDevice(TEST_USER_ACCESS_TOKEN, 7L, null))
        .thenReturn(ResponseEntity.noContent().build());

    mockMvc
        .perform(delete(DEVICES + "/7").session(session).with(csrf()))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

    verify(userClient).deleteTrustedDevice(TEST_USER_ACCESS_TOKEN, 7L, null);
    assertThat(session.isInvalid()).isFalse();
  }

  @ParameterizedTest
  @CsvSource({
    "GET,/api/user/me",
    "GET,/api/user/me/trusted-devices",
    "PATCH,/api/user/me",
    "PATCH,/api/user/me/password",
    "DELETE,/api/user/me",
    "DELETE,/api/user/me/trusted-devices/7"
  })
  void allUserRoutesRequireAuthentication(String method, String path) throws Exception {
    mockMvc
        .perform(request(HttpMethod.valueOf(method), path).with(csrf()))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-001"));

    verifyNoInteractions(userClient);
  }

  @ParameterizedTest
  @CsvSource({
    "PATCH,/api/user/me",
    "PATCH,/api/user/me/password",
    "DELETE,/api/user/me",
    "DELETE,/api/user/me/trusted-devices/7"
  })
  void mutationsRequireCsrf(String method, String path) throws Exception {
    mockMvc
        .perform(request(HttpMethod.valueOf(method), path).session(authenticatedSession()))
        .andExpect(status().isForbidden())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-002"));

    verifyNoInteractions(userClient);
  }

  @Test
  void securityPrincipalWithoutBffAuthenticationCannotCallDownstream() throws Exception {
    var session = new MockHttpSession();
    sessionLifetime.recordAuthentication(session);

    mockMvc
        .perform(get(ME).session(session).with(user("investor")))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-001"));

    verifyNoInteractions(userClient);
  }

  @ParameterizedTest
  @CsvSource({"PATCH,/api/user/me/password", "DELETE,/api/user/me"})
  void failedSensitiveMutationKeepsSessionAndDoesNotExpireCookie(String method, String path)
      throws Exception {
    var session = authenticatedSession();
    var failure = new ResourceAccessException("private connection details");
    if (method.equals("PATCH")) {
      when(userClient.updatePassword(TEST_USER_ACCESS_TOKEN, passwordUpdate())).thenThrow(failure);
    } else {
      when(userClient.deleteUser(TEST_USER_ACCESS_TOKEN)).thenThrow(failure);
    }

    mockMvc
        .perform(
            request(HttpMethod.valueOf(method), path)
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(resourceBody("user/update-password-request.json")))
        .andExpect(status().isServiceUnavailable())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
        .andExpect(jsonPath("$.code").value("BFF-006"));

    assertThat(session.isInvalid()).isFalse();
    assertThat(
            ((BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE))
                .accessToken())
        .isEqualTo(TEST_USER_ACCESS_TOKEN);
    if (method.equals("PATCH")) {
      verify(userClient).updatePassword(TEST_USER_ACCESS_TOKEN, passwordUpdate());
    } else {
      verify(userClient).deleteUser(TEST_USER_ACCESS_TOKEN);
    }
  }

  @Test
  void structuredDownstreamRejectionIsPreservedThroughUserRoute() throws Exception {
    String error = resourceBody("user/structured-error.json");
    when(userClient.retrieveUser(TEST_USER_ACCESS_TOKEN))
        .thenThrow(
            new HttpClientErrorException(
                HttpStatus.CONFLICT,
                "Conflict",
                HttpHeaders.EMPTY,
                error.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8));

    mockMvc
        .perform(get(ME).session(authenticatedSession()))
        .andExpect(status().isConflict())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("USER-TEST"))
        .andExpect(jsonPath("$.type").value("ACCOUNT_REJECTED"))
        .andExpect(jsonPath("$.description").value("Account operation rejected"));
  }

  @ParameterizedTest
  @MethodSource("downstreamFailures")
  void downstreamFailuresUseSafePublicErrors(
      RestClientException failure, ErrorDefinition expected, int expectedStatus) throws Exception {
    when(userClient.retrieveUser(TEST_USER_ACCESS_TOKEN)).thenThrow(failure);

    mockMvc
        .perform(get(ME).session(authenticatedSession()))
        .andExpect(status().is(expectedStatus))
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value(expected.code()))
        .andExpect(jsonPath("$.type").value(expected.type()))
        .andExpect(jsonPath("$.description").value(expected.description()));
  }

  private static Stream<Arguments> downstreamFailures() {
    byte[] privateBody = "private downstream details".getBytes(StandardCharsets.UTF_8);
    return Stream.of(
        Arguments.of(
            new HttpClientErrorException(
                HttpStatus.BAD_REQUEST,
                "Bad Request",
                HttpHeaders.EMPTY,
                privateBody,
                StandardCharsets.UTF_8),
            ErrorDefinition.DOWNSTREAM_REQUEST_REJECTED,
            400),
        Arguments.of(
            new HttpServerErrorException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Server Error",
                HttpHeaders.EMPTY,
                privateBody,
                StandardCharsets.UTF_8),
            ErrorDefinition.DOWNSTREAM_FAILURE,
            502),
        Arguments.of(
            new ResourceAccessException("private timeout details", new SocketTimeoutException()),
            ErrorDefinition.DOWNSTREAM_TIMEOUT,
            504),
        Arguments.of(
            new ResourceAccessException("private connection details"),
            ErrorDefinition.DOWNSTREAM_UNAVAILABLE,
            503),
        Arguments.of(
            new RestClientException("private decoding details"),
            ErrorDefinition.DOWNSTREAM_FAILURE,
            502));
  }

  private void assertExpiredSessionCookie(List<String> cookies) {
    assertThat(cookies)
        .singleElement()
        .asString()
        .contains("TYCHE_SESSION=", "Max-Age=0", "Path=/", "HttpOnly", "Secure", "SameSite=Lax")
        .doesNotContain("trusted_device");
  }

  private MockHttpSession authenticatedSession() {
    var session = new MockHttpSession();
    sessionLifetime.recordAuthentication(session);
    session.setAttribute(
        BffAuthentication.SESSION_ATTRIBUTE,
        new BffAuthentication(TEST_USER_ACCESS_TOKEN, TEST_USER_REFRESH_TOKEN, profile()));
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(TEST_EMAIL, null, List.of()));
    session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    return session;
  }

  private static UserResponseDto profile() {
    return new UserResponseDto(1L, TEST_EMAIL, TEST_USERNAME, LocalDateTime.of(2026, 1, 1, 12, 0));
  }

  private UserPasswordUpdateRequestDto passwordUpdate() {
    return new UserPasswordUpdateRequestDto(
        TEST_CURRENT_PASSWORD, TEST_USER_PASSWORD, TEST_USER_PASSWORD);
  }

  private static String resourceBody(String resourceName) throws IOException {
    try (var input =
        UserControllerIntegrationTest.class.getClassLoader().getResourceAsStream(resourceName)) {
      if (input == null) {
        throw new IllegalStateException("Test resource not found: " + resourceName);
      }
      return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }
  }
}
