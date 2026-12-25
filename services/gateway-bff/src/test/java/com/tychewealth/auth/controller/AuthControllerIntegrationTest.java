package com.tychewealth.auth.controller;

import static com.tychewealth.auth.controller.AuthApiConstants.FORGOT_PASSWORD_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.LOGIN_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.LOGOUT_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.REFRESH_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.REGISTER_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.RESEND_VERIFICATION_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.RESET_PASSWORD_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.VERIFY_LOGIN_DEVICE_PATH;
import static com.tychewealth.auth.controller.AuthApiConstants.VERIFY_REGISTRATION_PATH;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_ACCESS_TOKEN;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_DEVICE_TOKEN;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_EMAIL;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_NEW_PASSWORD;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_PASSWORD;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_REFRESH_TOKEN;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_RESET_TOKEN;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_ROTATED_ACCESS_TOKEN;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_ROTATED_REFRESH_TOKEN;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_TRUSTED_DEVICE_COOKIE;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_USERNAME;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_VERIFICATION_TOKEN;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.auth.controller.impl.AuthApiController;
import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.config.BffSecurityConfiguration;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.security.controller.CsrfTokenController;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.testconfig.BffMvcTestConfiguration;
import com.tychewealth.userclient.UserClient;
import com.tychewealth.userclient.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.LoginRequestDto;
import com.tychewealth.userclient.dto.auth.request.RefreshTokenRequestDto;
import com.tychewealth.userclient.dto.auth.request.RegisterRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.VerificationTokenRequestDto;
import com.tychewealth.userclient.dto.auth.response.LoginResponseDto;
import com.tychewealth.userclient.dto.auth.response.RefreshTokenResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

@SpringBootTest(
    classes = {
      BffSecurityConfiguration.class,
      ErrorHandler.class,
      AuthApiController.class,
      com.tychewealth.auth.service.impl.BffAuthenticationServiceImpl.class,
      CsrfTokenController.class,
      BffMvcTestConfiguration.class
    })
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {
  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private BffSessionLifetime sessionLifetime;
  @MockitoBean private UserClient userClient;

  @Test
  void registerForwardsRequestAndReturnsPublicUserWithoutCaching() throws Exception {
    UserResponseDto user = user();
    when(userClient.register(new RegisterRequestDto(TEST_EMAIL, TEST_USERNAME, TEST_PASSWORD)))
        .thenReturn(org.springframework.http.ResponseEntity.status(201).body(user));

    mockMvc
        .perform(
            post(REGISTER_PATH)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"email":"%s","username":"%s","password":"%s"}
                    """
                        .formatted(TEST_EMAIL, TEST_USERNAME, TEST_PASSWORD)))
        .andExpect(status().isCreated())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.email").value(TEST_EMAIL))
        .andExpect(jsonPath("$.username").value(TEST_USERNAME))
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(jsonPath("$.refreshToken").doesNotExist());

    verify(userClient).register(new RegisterRequestDto(TEST_EMAIL, TEST_USERNAME, TEST_PASSWORD));
  }

  @Test
  void loginMapsDownstreamClientErrorThroughTheSharedErrorHandler() throws Exception {
    String downstreamError =
        """
        {"code":"TYCHE-101","type":"AUTH_LOGIN_INVALID_CREDENTIALS","description":"The provided login credentials are invalid"}
        """;
    when(userClient.login(new LoginRequestDto(TEST_EMAIL, TEST_PASSWORD), null))
        .thenThrow(
            new HttpClientErrorException(
                HttpStatus.UNAUTHORIZED,
                "Unauthorized",
                HttpHeaders.EMPTY,
                downstreamError.getBytes(StandardCharsets.UTF_8),
                StandardCharsets.UTF_8));

    mockMvc
        .perform(
            post(LOGIN_PATH)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"email":"%s","password":"%s"}
                    """
                        .formatted(TEST_EMAIL, TEST_PASSWORD)))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("TYCHE-101"))
        .andExpect(jsonPath("$.type").value("AUTH_LOGIN_INVALID_CREDENTIALS"))
        .andExpect(jsonPath("$.description").value("The provided login credentials are invalid"));
  }

  @Test
  void loginMapsUnexpectedDownstreamClientFailureThroughTheSharedErrorHandler() throws Exception {
    when(userClient.login(new LoginRequestDto(TEST_EMAIL, TEST_PASSWORD), null))
        .thenThrow(new RestClientException("sensitive downstream response details"));

    mockMvc
        .perform(
            post(LOGIN_PATH)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"email":"%s","password":"%s"}
                    """
                        .formatted(TEST_EMAIL, TEST_PASSWORD)))
        .andExpect(status().isBadGateway())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-005"))
        .andExpect(jsonPath("$.type").value("SERVICE_ERROR"))
        .andExpect(
            jsonPath("$.description").value("Something went wrong. Please try again later."));
  }

  @Test
  void verifyRegistrationForwardsTokenAndTrustedDeviceCookie() throws Exception {
    when(userClient.verifyRegistration(new VerificationTokenRequestDto(TEST_VERIFICATION_TOKEN)))
        .thenReturn(
            org.springframework.http.ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, TEST_TRUSTED_DEVICE_COOKIE)
                .build());

    mockMvc
        .perform(
            post(VERIFY_REGISTRATION_PATH)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"verify-token\"}"))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, TEST_TRUSTED_DEVICE_COOKIE));

    verify(userClient).verifyRegistration(new VerificationTokenRequestDto(TEST_VERIFICATION_TOKEN));
  }

  @Test
  void verifyLoginDeviceForwardsTokenAndTrustedDeviceCookie() throws Exception {
    when(userClient.verifyLoginDevice(
            new VerificationTokenRequestDto(TEST_DEVICE_TOKEN), "device-secret"))
        .thenReturn(
            org.springframework.http.ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, TEST_TRUSTED_DEVICE_COOKIE)
                .build());

    mockMvc
        .perform(
            post(VERIFY_LOGIN_DEVICE_PATH)
                .with(csrf())
                .header(HttpHeaders.COOKIE, "other=value; trusted_device=device-secret")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"device-token\"}"))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, TEST_TRUSTED_DEVICE_COOKIE));

    verify(userClient)
        .verifyLoginDevice(new VerificationTokenRequestDto(TEST_DEVICE_TOKEN), "device-secret");
  }

  @Test
  void forgotPasswordForwardsEmailAndDoesNotCacheResponse() throws Exception {
    when(userClient.forgotPassword(new ForgotPasswordRequestDto(TEST_EMAIL)))
        .thenReturn(org.springframework.http.ResponseEntity.noContent().build());

    mockMvc
        .perform(
            post(FORGOT_PASSWORD_PATH)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"investor@example.com\"}"))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));

    verify(userClient).forgotPassword(new ForgotPasswordRequestDto(TEST_EMAIL));
  }

  @Test
  void resetPasswordForwardsPayloadAndDoesNotCacheResponse() throws Exception {
    ResetPasswordRequestDto request =
        new ResetPasswordRequestDto(TEST_RESET_TOKEN, TEST_NEW_PASSWORD, TEST_NEW_PASSWORD);
    when(userClient.resetPassword(request))
        .thenReturn(org.springframework.http.ResponseEntity.noContent().build());

    mockMvc
        .perform(
            post(RESET_PASSWORD_PATH)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"token":"reset-token","newPassword":"NewPassword1!","confirmNewPassword":"NewPassword1!"}
                    """))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));

    verify(userClient).resetPassword(request);
  }

  @Test
  void resendVerificationForwardsEmailAndDoesNotCacheResponse() throws Exception {
    ResendVerificationEmailRequestDto request = new ResendVerificationEmailRequestDto(TEST_EMAIL);
    when(userClient.resendVerificationEmail(request))
        .thenReturn(org.springframework.http.ResponseEntity.noContent().build());

    mockMvc
        .perform(
            post(RESEND_VERIFICATION_PATH)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"investor@example.com\"}"))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));

    verify(userClient).resendVerificationEmail(request);
  }

  @Test
  void loginStoresTokensInSessionAndDoesNotReturnThem() throws Exception {
    UserResponseDto user = user();
    LoginResponseDto downstreamResponse =
        new LoginResponseDto("Bearer", TEST_ACCESS_TOKEN, "refresh-secret", 900, user);
    when(userClient.login(new LoginRequestDto(TEST_EMAIL, TEST_PASSWORD), "device-secret"))
        .thenReturn(
            org.springframework.http.ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, TEST_TRUSTED_DEVICE_COOKIE)
                .body(downstreamResponse));
    MockHttpSession session = new MockHttpSession();

    mockMvc
        .perform(
            post(LOGIN_PATH)
                .session(session)
                .with(csrf())
                .header(HttpHeaders.COOKIE, "trusted_device=device-secret")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"email":"%s","password":"%s"}
                    """
                        .formatted(TEST_EMAIL, TEST_PASSWORD)))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(header().string(HttpHeaders.SET_COOKIE, TEST_TRUSTED_DEVICE_COOKIE))
        .andExpect(jsonPath("$.user.email").value(TEST_EMAIL))
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(jsonPath("$.refreshToken").doesNotExist());

    verify(userClient).login(new LoginRequestDto(TEST_EMAIL, TEST_PASSWORD), "device-secret");
    BffAuthentication authentication =
        (BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    org.assertj.core.api.Assertions.assertThat(authentication.accessToken())
        .isEqualTo(TEST_ACCESS_TOKEN);
    org.assertj.core.api.Assertions.assertThat(authentication.refreshToken())
        .isEqualTo("refresh-secret");
  }

  @Test
  void refreshForwardsSessionRefreshTokenAndKeepsRotatedTokensServerSide() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(userClient.refresh(new RefreshTokenRequestDto(TEST_REFRESH_TOKEN)))
        .thenReturn(
            org.springframework.http.ResponseEntity.ok(
                new RefreshTokenResponseDto(
                    "Bearer", TEST_ROTATED_ACCESS_TOKEN, 900, TEST_ROTATED_REFRESH_TOKEN)));

    mockMvc
        .perform(post(REFRESH_PATH).session(session).with(csrf()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(
            org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(""));

    verify(userClient).refresh(new RefreshTokenRequestDto(TEST_REFRESH_TOKEN));
    BffAuthentication authentication =
        (BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    org.assertj.core.api.Assertions.assertThat(authentication.accessToken())
        .isEqualTo(TEST_ROTATED_ACCESS_TOKEN);
    org.assertj.core.api.Assertions.assertThat(authentication.refreshToken())
        .isEqualTo(TEST_ROTATED_REFRESH_TOKEN);
  }

  @Test
  void refreshWithoutBffAuthenticationUsesTheSharedUnauthorizedError() throws Exception {
    MockHttpSession session = new MockHttpSession();
    sessionLifetime.recordAuthentication(session);

    mockMvc
        .perform(
            post(REFRESH_PATH)
                .session(session)
                .with(
                    org.springframework.security.test.web.servlet.request
                        .SecurityMockMvcRequestPostProcessors.user(TEST_USERNAME))
                .with(csrf()))
        .andExpect(status().isUnauthorized())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(jsonPath("$.code").value("BFF-001"))
        .andExpect(jsonPath("$.type").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.description").value("Authentication is required"));
  }

  @Test
  void logoutRevokesTokensInvalidatesSessionAndExpiresOnlyBffCookie() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(userClient.logout(TEST_ACCESS_TOKEN, new RefreshTokenRequestDto(TEST_REFRESH_TOKEN)))
        .thenReturn(org.springframework.http.ResponseEntity.noContent().build());

    mockMvc
        .perform(post(LOGOUT_PATH).session(session).with(csrf()))
        .andExpect(status().isNoContent())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
        .andExpect(
            header()
                .string(
                    HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("TYCHE_SESSION=")))
        .andExpect(
            header()
                .string(
                    HttpHeaders.SET_COOKIE,
                    org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("trusted_device"))));

    verify(userClient).logout(TEST_ACCESS_TOKEN, new RefreshTokenRequestDto(TEST_REFRESH_TOKEN));
    org.assertj.core.api.Assertions.assertThat(session.isInvalid()).isTrue();
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    sessionLifetime.recordAuthentication(session);
    session.setAttribute(
        BffAuthentication.SESSION_ATTRIBUTE,
        new BffAuthentication(TEST_ACCESS_TOKEN, TEST_REFRESH_TOKEN, user()));
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(TEST_EMAIL, null, List.of()));
    session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
    return session;
  }

  private UserResponseDto user() {
    return new UserResponseDto(1L, TEST_EMAIL, TEST_USERNAME, LocalDateTime.now());
  }
}
