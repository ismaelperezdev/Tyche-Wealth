package com.tychewealth.auth.service;

import static com.tychewealth.shared.logging.LogConstants.AUTH;
import static com.tychewealth.shared.logging.LogConstants.LOGOUT_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REFRESH_ACTION;
import static com.tychewealth.shared.logging.LogConstants.REQUEST_FAILURE;
import static com.tychewealth.shared.logging.LogConstants.SESSION_ALREADY_INVALIDATED;
import static com.tychewealth.shared.logging.LogConstants.TOKEN_REVOCATION_FAILURE_MESSAGE;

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
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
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
public class BffAuthenticationService {
  private final UserClient userClient;
  private final BffSessionLifetime sessionLifetime;

  public BffAuthenticationService(UserClient userClient, BffSessionLifetime sessionLifetime) {
    this.userClient = Objects.requireNonNull(userClient);
    this.sessionLifetime = Objects.requireNonNull(sessionLifetime);
  }

  public ResponseEntity<LoginResponseDto> login(
      LoginRequestDto request,
      String trustedDeviceToken,
      HttpServletRequest servletRequest,
      HttpServletResponse servletResponse) {
    var session = servletRequest.getSession();
    synchronized (session) {
      requireValidSession(session);
      ResponseEntity<LoginResponseDto> response = userClient.login(request, trustedDeviceToken);
      LoginResponseDto body =
          Objects.requireNonNull(response.getBody(), "Login response body is required");
      requireValidSession(session);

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

      ResponseEntity.BodyBuilder result =
          ResponseEntity.status(response.getStatusCode())
              .cacheControl(org.springframework.http.CacheControl.noStore());
      String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
      if (StringUtils.hasText(setCookie)) {
        result.header(HttpHeaders.SET_COOKIE, setCookie);
      }
      return result.body(body);
    }
  }

  public ResponseEntity<UserResponseDto> register(RegisterRequestDto request) {
    ResponseEntity<UserResponseDto> response = userClient.register(request);
    return ResponseEntity.status(response.getStatusCode())
        .cacheControl(org.springframework.http.CacheControl.noStore())
        .body(response.getBody());
  }

  public ResponseEntity<Void> verifyRegistration(VerificationTokenRequestDto request) {
    return forwardVerificationResponse(userClient.verifyRegistration(request));
  }

  public ResponseEntity<Void> verifyLoginDevice(
      VerificationTokenRequestDto request, String trustedDeviceToken) {
    return forwardVerificationResponse(userClient.verifyLoginDevice(request, trustedDeviceToken));
  }

  public ResponseEntity<Void> forgotPassword(ForgotPasswordRequestDto request) {
    ResponseEntity<Void> response = userClient.forgotPassword(request);
    return ResponseEntity.status(response.getStatusCode())
        .cacheControl(org.springframework.http.CacheControl.noStore())
        .build();
  }

  public ResponseEntity<Void> resetPassword(ResetPasswordRequestDto request) {
    ResponseEntity<Void> response = userClient.resetPassword(request);
    return ResponseEntity.status(response.getStatusCode())
        .cacheControl(org.springframework.http.CacheControl.noStore())
        .build();
  }

  public ResponseEntity<Void> resendVerificationEmail(ResendVerificationEmailRequestDto request) {
    ResponseEntity<Void> response = userClient.resendVerificationEmail(request);
    return ResponseEntity.status(response.getStatusCode())
        .cacheControl(org.springframework.http.CacheControl.noStore())
        .build();
  }

  public ResponseEntity<Void> refresh(HttpServletRequest servletRequest) {
    var session = servletRequest.getSession(false);
    if (session == null) {
      throw new AuthenticationCredentialsNotFoundException("Authentication is required");
    }

    synchronized (session) {
      BffAuthentication current = sessionAuthentication(session, REFRESH_ACTION);
      if (current == null) {
        throw new AuthenticationCredentialsNotFoundException("Authentication is required");
      }

      ResponseEntity<RefreshTokenResponseDto> response =
          userClient.refresh(new RefreshTokenRequestDto(current.refreshToken()));
      RefreshTokenResponseDto body =
          Objects.requireNonNull(response.getBody(), "Refresh response body is required");
      session.setAttribute(
          BffAuthentication.SESSION_ATTRIBUTE,
          new BffAuthentication(body.accessToken(), body.refreshToken(), current.user()));
      return ResponseEntity.status(response.getStatusCode())
          .cacheControl(org.springframework.http.CacheControl.noStore())
          .build();
    }
  }

  public ResponseEntity<Void> logout(HttpServletRequest servletRequest) {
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

    return ResponseEntity.noContent()
        .cacheControl(org.springframework.http.CacheControl.noStore())
        .build();
  }

  private BffAuthentication sessionAuthentication(HttpSession session, String action) {
    try {
      return (BffAuthentication) session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    } catch (IllegalStateException exception) {
      log.debug(SESSION_ALREADY_INVALIDATED, AUTH, action, exception);
      return null;
    }
  }

  private void requireValidSession(HttpSession session) {
    try {
      session.getCreationTime();
    } catch (IllegalStateException exception) {
      throw new AuthenticationCredentialsNotFoundException("Authentication is required", exception);
    }
  }

  private ResponseEntity<Void> forwardVerificationResponse(ResponseEntity<Void> response) {
    ResponseEntity.BodyBuilder result =
        ResponseEntity.status(response.getStatusCode())
            .cacheControl(org.springframework.http.CacheControl.noStore());
    String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
    if (StringUtils.hasText(setCookie)) {
      result.header(HttpHeaders.SET_COOKIE, setCookie);
    }
    return result.build();
  }
}
