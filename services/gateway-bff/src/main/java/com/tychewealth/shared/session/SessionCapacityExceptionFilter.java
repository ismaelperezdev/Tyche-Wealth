package com.tychewealth.shared.session;

import com.tychewealth.shared.error.handler.ErrorDefinition;
import com.tychewealth.shared.error.handler.ErrorHandler;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.apache.catalina.session.TooManyActiveSessionsException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Translates an active-session limit rejection to the BFF error contract. */
public class SessionCapacityExceptionFilter extends OncePerRequestFilter {
  private final ErrorHandler errorHandler;

  public SessionCapacityExceptionFilter(ErrorHandler errorHandler) {
    this.errorHandler = errorHandler;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    try {
      filterChain.doFilter(request, response);
    } catch (IOException | ServletException | RuntimeException exception) {
      if (containsSessionCapacityException(exception)) {
        errorHandler.handle(response, ErrorDefinition.SESSION_CAPACITY_REACHED);
        return;
      }
      throw exception;
    }
  }

  private boolean containsSessionCapacityException(Throwable throwable) {
    for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
      if (cause instanceof TooManyActiveSessionsException) {
        return true;
      }
    }
    return false;
  }
}
