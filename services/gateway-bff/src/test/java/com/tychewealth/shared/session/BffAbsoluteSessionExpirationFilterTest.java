package com.tychewealth.shared.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.shared.error.handler.ErrorHandler;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

class BffAbsoluteSessionExpirationFilterTest {
  private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void rejectsAndInvalidatesExpiredAuthenticatedSession() throws Exception {
    BffAbsoluteSessionExpirationFilter filter = filterAt(NOW);
    MockHttpSession session = sessionAuthenticatedAt(NOW.minus(Duration.ofHours(8)));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    MockHttpServletResponse response = new MockHttpServletResponse();
    authenticate();
    AtomicBoolean chainInvoked = new AtomicBoolean();

    filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> chainInvoked.set(true));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("\"code\":\"BFF-001\"");
    assertThat(session.isInvalid()).isTrue();
    assertThat(chainInvoked).isFalse();
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }

  @Test
  void rejectsAuthenticatedRequestWithoutSession() throws Exception {
    BffAbsoluteSessionExpirationFilter filter = filterAt(NOW);
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    authenticate();
    AtomicBoolean chainInvoked = new AtomicBoolean();

    filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> chainInvoked.set(true));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(chainInvoked).isFalse();
  }

  @Test
  void rejectsRequestWhenSessionWasInvalidatedConcurrently() throws Exception {
    BffAbsoluteSessionExpirationFilter filter = filterAt(NOW);
    HttpSession session = mock(HttpSession.class);
    when(session.getAttribute(BffSessionLifetime.AUTHENTICATED_AT_ATTRIBUTE))
        .thenThrow(new IllegalStateException("Session has been invalidated"));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    MockHttpServletResponse response = new MockHttpServletResponse();
    authenticate();
    AtomicBoolean chainInvoked = new AtomicBoolean();

    filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> chainInvoked.set(true));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("\"code\":\"BFF-001\"");
    assertThat(chainInvoked).isFalse();
  }

  @Test
  void allowsAuthenticatedSessionBeforeAbsoluteDeadline() throws Exception {
    BffAbsoluteSessionExpirationFilter filter = filterAt(NOW);
    MockHttpSession session = sessionAuthenticatedAt(NOW.minus(Duration.ofHours(8)).plusNanos(1));
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setSession(session);
    MockHttpServletResponse response = new MockHttpServletResponse();
    authenticate();
    AtomicBoolean chainInvoked = new AtomicBoolean();

    filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> chainInvoked.set(true));

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(session.isInvalid()).isFalse();
    assertThat(chainInvoked).isTrue();
  }

  @Test
  void doesNotEnforceAuthenticatedLifetimeForAnonymousAuthentication() throws Exception {
    BffAbsoluteSessionExpirationFilter filter = filterAt(NOW);
    SecurityContextHolder.getContext()
        .setAuthentication(
            new AnonymousAuthenticationToken(
                "key", "anonymous", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicBoolean chainInvoked = new AtomicBoolean();

    filter.doFilter(request, response, (wrappedRequest, wrappedResponse) -> chainInvoked.set(true));

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(chainInvoked).isTrue();
  }

  private BffAbsoluteSessionExpirationFilter filterAt(Instant now) {
    BffSessionLifetime lifetime =
        new BffSessionLifetime(Duration.ofHours(8), Clock.fixed(now, ZoneOffset.UTC));
    return new BffAbsoluteSessionExpirationFilter(lifetime, new ErrorHandler(new ObjectMapper()));
  }

  private MockHttpSession sessionAuthenticatedAt(Instant authenticatedAt) {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(BffSessionLifetime.AUTHENTICATED_AT_ATTRIBUTE, authenticatedAt);
    return session;
  }

  private void authenticate() {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                "investor", "n/a", AuthorityUtils.NO_AUTHORITIES));
  }
}
