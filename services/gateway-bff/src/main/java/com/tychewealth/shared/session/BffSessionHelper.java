package com.tychewealth.shared.session;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.error.handler.ErrorDefinition;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;

/** Validates the server-side browser session and retrieves its BFF authentication data. */
@Slf4j
public class BffSessionHelper {

  public HttpSession requireSession(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    if (session == null) {
      throw authenticationRequired();
    }
    requireValidSession(session);
    return session;
  }

  public BffAuthentication requireAuthentication(HttpSession session) {
    requireValidSession(session);
    Object authentication;
    try {
      authentication = session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
    } catch (IllegalStateException exception) {
      throw new AuthenticationCredentialsNotFoundException(
          ErrorDefinition.UNAUTHORIZED.description(), exception);
    }
    if (authentication instanceof BffAuthentication bffAuthentication) {
      return bffAuthentication;
    }
    throw authenticationRequired();
  }

  public void invalidateSession(HttpSession session) {
    SecurityContextHolder.clearContext();
    try {
      session.invalidate();
    } catch (IllegalStateException exception) {
      log.debug("Session was already invalidated during cleanup", exception);
    }
  }

  public void requireValidSession(HttpSession session) {
    try {
      session.getCreationTime();
    } catch (IllegalStateException exception) {
      throw new AuthenticationCredentialsNotFoundException(
          ErrorDefinition.UNAUTHORIZED.description(), exception);
    }
  }

  private AuthenticationCredentialsNotFoundException authenticationRequired() {
    return new AuthenticationCredentialsNotFoundException(
        ErrorDefinition.UNAUTHORIZED.description());
  }
}
