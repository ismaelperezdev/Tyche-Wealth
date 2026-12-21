package com.tychewealth.auth.service;

import static com.tychewealth.testhelper.ConcurrentTestHelper.awaitBlocked;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.session.BffSessionLifetime;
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
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.client.RestClientException;

class BffAuthenticationServiceTest {
  private final UserClient userClient = org.mockito.Mockito.mock(UserClient.class);
  private final BffSessionLifetime sessionLifetime =
      new BffSessionLifetime(Duration.ofHours(8), Clock.systemUTC());
  private final BffAuthenticationService authenticationService =
      new BffAuthenticationService(userClient, sessionLifetime);

  @Test
  void forgotPasswordForwardsRequestAndDoesNotCacheResponse() {
    ForgotPasswordRequestDto request = new ForgotPasswordRequestDto("investor@example.com");
    when(userClient.forgotPassword(request)).thenReturn(ResponseEntity.noContent().build());

    ResponseEntity<Void> response = authenticationService.forgotPassword(request);

    verify(userClient).forgotPassword(request);
    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
  }

  @Test
  void resetPasswordForwardsRequestAndDoesNotCacheResponse() {
    ResetPasswordRequestDto request =
        new ResetPasswordRequestDto("reset-token", "NewPassword1!", "NewPassword1!");
    when(userClient.resetPassword(request)).thenReturn(ResponseEntity.noContent().build());

    ResponseEntity<Void> response = authenticationService.resetPassword(request);

    verify(userClient).resetPassword(request);
    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
  }

  @Test
  void resendVerificationEmailForwardsRequestAndDoesNotCacheResponse() {
    ResendVerificationEmailRequestDto request =
        new ResendVerificationEmailRequestDto("investor@example.com");
    when(userClient.resendVerificationEmail(request))
        .thenReturn(ResponseEntity.noContent().build());

    ResponseEntity<Void> response = authenticationService.resendVerificationEmail(request);

    verify(userClient).resendVerificationEmail(request);
    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
  }

  @Test
  void registerForwardsRequestAndReturnsOnlyPublicUserData() {
    RegisterRequestDto request =
        new RegisterRequestDto("investor@example.com", "investor", "Password1!");
    UserResponseDto user =
        new UserResponseDto(1L, "investor@example.com", "investor", LocalDateTime.now());
    when(userClient.register(request)).thenReturn(ResponseEntity.status(201).body(user));

    ResponseEntity<UserResponseDto> response = authenticationService.register(request);

    verify(userClient).register(request);
    assertThat(response.getStatusCode().value()).isEqualTo(201);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getBody()).isEqualTo(user);
  }

  @Test
  void verifyRegistrationForwardsTrustedDeviceCookieWithoutCaching() {
    VerificationTokenRequestDto request = new VerificationTokenRequestDto("verification-secret");
    when(userClient.verifyRegistration(request))
        .thenReturn(
            ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, "trusted_device=device-secret; HttpOnly")
                .build());

    ResponseEntity<Void> response = authenticationService.verifyRegistration(request);

    verify(userClient).verifyRegistration(request);
    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
        .isEqualTo("trusted_device=device-secret; HttpOnly");
  }

  @Test
  void verifyLoginDeviceForwardsTrustedDeviceCookieWithoutCaching() {
    VerificationTokenRequestDto request = new VerificationTokenRequestDto("verification-secret");
    when(userClient.verifyLoginDevice(request, "device-secret"))
        .thenReturn(
            ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, "trusted_device=device-secret; HttpOnly")
                .build());

    ResponseEntity<Void> response =
        authenticationService.verifyLoginDevice(request, "device-secret");

    verify(userClient).verifyLoginDevice(request, "device-secret");
    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
        .isEqualTo("trusted_device=device-secret; HttpOnly");
  }

  @Test
  void storesTokensInSessionAndForwardsTrustedDeviceCookie() {
    LoginRequestDto request = new LoginRequestDto("investor@example.com", "password");
    UserResponseDto user =
        new UserResponseDto(1L, "investor@example.com", "investor", LocalDateTime.now());
    LoginResponseDto loginResponse =
        new LoginResponseDto("Bearer", "access-secret", "refresh-secret", 900, user);
    when(userClient.login(request, "device-secret"))
        .thenReturn(
            ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, "trusted_device=device-secret; HttpOnly")
                .body(loginResponse));
    MockHttpServletRequest servletRequest = new MockHttpServletRequest();
    servletRequest.getSession();
    MockHttpServletResponse servletResponse = new MockHttpServletResponse();

    ResponseEntity<LoginResponseDto> response =
        authenticationService.login(request, "device-secret", servletRequest, servletResponse);

    verify(userClient).login(request, "device-secret");
    assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
        .isEqualTo("trusted_device=device-secret; HttpOnly");
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    var session = servletRequest.getSession(false);
    BffAuthentication authentication =
        (BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    assertThat(authentication.accessToken()).isEqualTo("access-secret");
    assertThat(authentication.refreshToken()).isEqualTo("refresh-secret");
    assertThat(session.getAttribute(BffSessionLifetime.AUTHENTICATED_AT_ATTRIBUTE)).isNotNull();
    assertThat(session.getAttribute("SPRING_SECURITY_CONTEXT")).isNotNull();
  }

  @Test
  void refreshRotatesTokensInsideSessionAndDoesNotReturnThem() {
    var session = new org.springframework.mock.web.MockHttpSession();
    UserResponseDto user =
        new UserResponseDto(1L, "investor@example.com", "investor", LocalDateTime.now());
    session.setAttribute(
        BffAuthentication.SESSION_ATTRIBUTE,
        new BffAuthentication("old-access", "old-refresh", user));
    MockHttpServletRequest servletRequest = new MockHttpServletRequest();
    servletRequest.setSession(session);
    when(userClient.refresh(new RefreshTokenRequestDto("old-refresh")))
        .thenReturn(
            ResponseEntity.ok(
                new RefreshTokenResponseDto("Bearer", "new-access", 900, "new-refresh")));

    ResponseEntity<Void> response = authenticationService.refresh(servletRequest);

    verify(userClient).refresh(new RefreshTokenRequestDto("old-refresh"));
    assertThat(response.getStatusCode().value()).isEqualTo(200);
    assertThat(response.getBody()).isNull();
    BffAuthentication updated =
        (BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    assertThat(updated.accessToken()).isEqualTo("new-access");
    assertThat(updated.refreshToken()).isEqualTo("new-refresh");
    assertThat(updated.user()).isEqualTo(user);
  }

  @Test
  void loginWaitsForRefreshAndCommitsItsOwnAuthenticationAfterward() throws Exception {
    var session = authenticatedSession();
    HttpServletRequest refreshRequest = requestFor(session);
    CountDownLatch refreshReachedUserService = new CountDownLatch(1);
    CountDownLatch allowRefreshToFinish = new CountDownLatch(1);
    when(userClient.refresh(new RefreshTokenRequestDto("refresh-secret")))
        .thenAnswer(
            invocation -> {
              refreshReachedUserService.countDown();
              if (!allowRefreshToFinish.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting to finish refresh");
              }
              return ResponseEntity.ok(
                  new RefreshTokenResponseDto("Bearer", "rotated-access", 900, "rotated-refresh"));
            });

    LoginRequestDto loginRequest = new LoginRequestDto("investor-b@example.com", "password");
    UserResponseDto userB =
        new UserResponseDto(2L, "investor-b@example.com", "investor-b", LocalDateTime.now());
    LoginResponseDto loginResponse =
        new LoginResponseDto("Bearer", "access-b", "refresh-b", 900, userB);
    when(userClient.login(loginRequest, null)).thenReturn(ResponseEntity.ok(loginResponse));
    CountDownLatch loginReachedSession = new CountDownLatch(1);
    AtomicReference<Thread> loginThread = new AtomicReference<>();
    HttpServletRequest loginServletRequest = org.mockito.Mockito.mock(HttpServletRequest.class);
    when(loginServletRequest.getSession())
        .thenAnswer(
            invocation -> {
              loginThread.set(Thread.currentThread());
              loginReachedSession.countDown();
              return session;
            });
    MockHttpServletResponse loginServletResponse = new MockHttpServletResponse();
    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      var refresh = executor.submit(() -> authenticationService.refresh(refreshRequest));
      assertThat(refreshReachedUserService.await(5, TimeUnit.SECONDS)).isTrue();
      var login =
          executor.submit(
              () ->
                  authenticationService.login(
                      loginRequest, null, loginServletRequest, loginServletResponse));
      assertThat(loginReachedSession.await(5, TimeUnit.SECONDS)).isTrue();
      awaitBlocked(loginThread.get(), Duration.ofSeconds(5));
      allowRefreshToFinish.countDown();

      assertThat(refresh.get(5, TimeUnit.SECONDS).getStatusCode().value()).isEqualTo(200);
      assertThat(login.get(5, TimeUnit.SECONDS).getBody()).isEqualTo(loginResponse);
    } finally {
      allowRefreshToFinish.countDown();
      executor.shutdownNow();
    }

    verify(userClient).login(loginRequest, null);
    BffAuthentication updated =
        (BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    assertThat(updated.accessToken()).isEqualTo("access-b");
    assertThat(updated.refreshToken()).isEqualTo("refresh-b");
    assertThat(updated.user()).isEqualTo(userB);
  }

  @Test
  void logoutRevokesBothTokensAndInvalidatesTheLocalSession() {
    var session = authenticatedSession();
    MockHttpServletRequest servletRequest = new MockHttpServletRequest();
    servletRequest.setSession(session);

    ResponseEntity<Void> response = authenticationService.logout(servletRequest);

    verify(userClient).logout("access-secret", new RefreshTokenRequestDto("refresh-secret"));
    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void logoutInvalidatesTheLocalSessionWhenRemoteRevocationFails() {
    var session = authenticatedSession();
    MockHttpServletRequest servletRequest = new MockHttpServletRequest();
    servletRequest.setSession(session);
    when(userClient.logout("access-secret", new RefreshTokenRequestDto("refresh-secret")))
        .thenThrow(new RestClientException("User Service unavailable"));

    ResponseEntity<Void> response = authenticationService.logout(servletRequest);

    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void refreshWaitingForLogoutReturnsUnauthorizedAfterSessionInvalidation() throws Exception {
    MockHttpSession session = authenticatedSession();
    HttpServletRequest logoutRequest = requestFor(session);
    CountDownLatch refreshReachedSession = new CountDownLatch(1);
    AtomicReference<Thread> refreshThread = new AtomicReference<>();
    HttpServletRequest refreshRequest = org.mockito.Mockito.mock(HttpServletRequest.class);
    when(refreshRequest.getSession(false))
        .thenAnswer(
            invocation -> {
              refreshThread.set(Thread.currentThread());
              refreshReachedSession.countDown();
              return session;
            });
    CountDownLatch logoutReachedUserService = new CountDownLatch(1);
    CountDownLatch allowLogoutToFinish = new CountDownLatch(1);
    when(userClient.logout("access-secret", new RefreshTokenRequestDto("refresh-secret")))
        .thenAnswer(
            invocation -> {
              logoutReachedUserService.countDown();
              if (!allowLogoutToFinish.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting to finish logout");
              }
              return ResponseEntity.noContent().build();
            });

    ExecutorService executor = Executors.newFixedThreadPool(2);
    try {
      var logout = executor.submit(() -> authenticationService.logout(logoutRequest));
      assertThat(logoutReachedUserService.await(5, TimeUnit.SECONDS)).isTrue();
      var refresh = executor.submit(() -> authenticationService.refresh(refreshRequest));
      assertThat(refreshReachedSession.await(5, TimeUnit.SECONDS)).isTrue();
      awaitBlocked(refreshThread.get(), Duration.ofSeconds(5));
      allowLogoutToFinish.countDown();

      assertThat(logout.get(5, TimeUnit.SECONDS).getStatusCode().value()).isEqualTo(204);
      assertThatThrownBy(() -> refresh.get(5, TimeUnit.SECONDS))
          .hasCauseInstanceOf(AuthenticationCredentialsNotFoundException.class);
    } finally {
      allowLogoutToFinish.countDown();
      executor.shutdownNow();
    }

    verify(userClient, never()).refresh(new RefreshTokenRequestDto("refresh-secret"));
    assertThat(session.isInvalid()).isTrue();
  }

  private HttpServletRequest requestFor(MockHttpSession session) {
    HttpServletRequest request = org.mockito.Mockito.mock(HttpServletRequest.class);
    when(request.getSession(false)).thenReturn(session);
    return request;
  }

  private org.springframework.mock.web.MockHttpSession authenticatedSession() {
    var session = new org.springframework.mock.web.MockHttpSession();
    UserResponseDto user =
        new UserResponseDto(1L, "investor@example.com", "investor", LocalDateTime.now());
    session.setAttribute(
        BffAuthentication.SESSION_ATTRIBUTE,
        new BffAuthentication("access-secret", "refresh-secret", user));
    return session;
  }
}
