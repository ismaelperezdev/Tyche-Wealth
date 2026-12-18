package com.tychewealth.shared.session;

import com.tychewealth.shared.error.handler.ErrorDefinition;
import com.tychewealth.shared.error.handler.ErrorHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Invalidates authenticated sessions when their absolute lifetime has elapsed. */
public class BffAbsoluteSessionExpirationFilter extends OncePerRequestFilter {
  private final BffSessionLifetime sessionLifetime;
  private final ErrorHandler errorHandler;

  public BffAbsoluteSessionExpirationFilter(
      BffSessionLifetime sessionLifetime, ErrorHandler errorHandler) {
    this.sessionLifetime = sessionLifetime;
    this.errorHandler = errorHandler;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (isAuthenticatedUser(authentication)) {
      HttpSession session = request.getSession(false);
      if (session == null || sessionLifetime.hasExpired(session)) {
        invalidate(session);
        SecurityContextHolder.clearContext();
        errorHandler.handle(response, ErrorDefinition.UNAUTHORIZED);
        return;
      }
    }

    filterChain.doFilter(request, response);
  }

  private boolean isAuthenticatedUser(Authentication authentication) {
    return authentication != null
        && authentication.isAuthenticated()
        && !(authentication instanceof AnonymousAuthenticationToken);
  }

  private void invalidate(HttpSession session) {
    if (session != null) {
      try {
        session.invalidate();
      } catch (IllegalStateException ignored) {
        // A concurrent request may already have invalidated the session.
      }
    }
  }
}
