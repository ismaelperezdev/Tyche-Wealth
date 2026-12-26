package com.tychewealth.auth.service.impl;

import static com.tychewealth.shared.logging.LogConstants.AUTH;
import static com.tychewealth.shared.logging.LogConstants.LOGOUT_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_FAILURE;
import static com.tychewealth.shared.logging.LogConstants.SESSION_ALREADY_INVALIDATED;
import static com.tychewealth.shared.logging.LogConstants.TOKEN_REVOCATION_FAILURE_MESSAGE;

import com.tychewealth.auth.service.BffAuthenticationService;
import com.tychewealth.auth.service.BffLoginResult;
import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.session.BffSessionHelper;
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
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
@Slf4j
public class BffAuthenticationServiceImpl implements BffAuthenticationService {
  private final UserClient userClient;
  private final BffSessionHelper sessionHelper;
  private final BffSessionLifetime sessionLifetime;

  public BffAuthenticationServiceImpl(
      UserClient userClient, BffSessionHelper sessionHelper, BffSessionLifetime sessionLifetime) {
    this.userClient = Objects.requireNonNull(userClient);
    this.sessionHelper = Objects.requireNonNull(sessionHelper);
    this.sessionLifetime = Objects.requireNonNull(sessionLifetime);
  }

  public BffLoginResult login(
      LoginRequestDto request,
      String trustedDeviceToken,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    var session = servletRequest.getSession();
    synchronized (session) {
      sessionHelper.requireValidSession(session);
      ResponseEntity<LoginResponseDto> response = userClient.login(request, trustedDeviceToken);
      LoginResponseDto body =
          Objects.requireNonNull(response.getBody(), "Login response body is required");
      sessionHelper.requireValidSession(session);

      servletRequest.changeSessionId();
      session.setAttribute(
          BffAuthentication.SESSION_ATTRIBUTE,
          new BffAuthentication(body.accessToken(), body.refreshToken(), body.user()));
      sessionLifetime.recordAuthentication(session);

      var authentication =
          UsernamePasswordAuthenticationToken.authenticated(
              body.user().email(), null, java.util.List.of());
      var context = SecurityContextHolder.createEmptyContext();
      context.setAuthentication(authentication);
      SecurityContextHolder.setContext(context);
      session.setAttribute(
          HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, context);
      new HttpSessionCsrfTokenRepository().saveToken(null, servletRequest, servletResponse);

      return new BffLoginResult(body, trustedDeviceCookie(response));
    }
  }

  public UserResponseDto register(RegisterRequestDto request) {
    ResponseEntity<UserResponseDto> response = userClient.register(request);
    return Objects.requireNonNull(response.getBody(), "Registration response body is required");
  }

  public Optional<String> verifyRegistration(VerificationTokenRequestDto request) {
    return trustedDeviceCookie(userClient.verifyRegistration(request));
  }

  public Optional<String> verifyLoginDevice(
      VerificationTokenRequestDto request, String trustedDeviceToken) {
    return trustedDeviceCookie(userClient.verifyLoginDevice(request, trustedDeviceToken));
  }

  public void forgotPassword(ForgotPasswordRequestDto request) {
    userClient.forgotPassword(request);
  }

  public void resetPassword(ResetPasswordRequestDto request) {
    userClient.resetPassword(request);
  }

  public void resendVerificationEmail(ResendVerificationEmailRequestDto request) {
    userClient.resendVerificationEmail(request);
  }

  public void refresh(HttpServletRequest servletRequest) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication current = sessionHelper.requireAuthentication(session);

      ResponseEntity<RefreshTokenResponseDto> response =
          userClient.refresh(new RefreshTokenRequestDto(current.refreshToken()));
      RefreshTokenResponseDto body =
          Objects.requireNonNull(response.getBody(), "Refresh response body is required");
      session.setAttribute(
          BffAuthentication.SESSION_ATTRIBUTE,
          new BffAuthentication(body.accessToken(), body.refreshToken(), current.user()));
    }
  }

  public void logout(HttpServletRequest servletRequest) {
    var session = servletRequest.getSession(false);
    if (session != null) {
      synchronized (session) {
        try {
          BffAuthentication current = sessionAuthentication(session, LOGOUT_ACTION);
          if (current != null) {
            userClient.logout(
                current.accessToken(), new RefreshTokenRequestDto(current.refreshToken()));
          }
        } catch (RestClientException exception) {
          String failureDetails =
              exception instanceof RestClientResponseException responseException
                  ? "HTTP status " + responseException.getStatusCode().value()
                  : exception.getClass().getSimpleName();
          log.warn(
              REQUEST_FAILURE,
              AUTH,
              LOGOUT_ACTION,
              TOKEN_REVOCATION_FAILURE_MESSAGE,
              failureDetails);
        } finally {
          SecurityContextHolder.clearContext();
          try {
            session.invalidate();
          } catch (IllegalStateException exception) {
            log.debug(SESSION_ALREADY_INVALIDATED, AUTH, LOGOUT_ACTION, exception);
          }
        }
      }
    } else {
      SecurityContextHolder.clearContext();
    }
  }

  private BffAuthentication sessionAuthentication(HttpSession session, String action) {
    try {
      return (BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    } catch (IllegalStateException exception) {
      log.debug(SESSION_ALREADY_INVALIDATED, AUTH, action, exception);
      return null;
    }
  }

  private Optional<String> trustedDeviceCookie(ResponseEntity<?> response) {
    String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
    return StringUtils.hasText(setCookie) ? Optional.of(setCookie) : Optional.empty();
  }
}
