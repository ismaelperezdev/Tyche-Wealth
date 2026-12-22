package com.tychewealth.shared.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.error.handler.ErrorDefinition;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class BffSessionHelperTest {
  private final BffSessionHelper sessionHelper = new BffSessionHelper();

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void requireSessionReturnsExistingValidSession() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = new MockHttpSession();
    request.setSession(session);

    assertThat(sessionHelper.requireSession(request)).isSameAs(session);
  }

  @Test
  void requireSessionRejectsMissingSessionWithoutCreatingOne() {
    MockHttpServletRequest request = new MockHttpServletRequest();

    assertThatThrownBy(() -> sessionHelper.requireSession(request))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage(ErrorDefinition.UNAUTHORIZED.description())
        .hasNoCause();
    assertThat(request.getSession(false)).isNull();
  }

  @Test
  void requireSessionRejectsInvalidSession() {
    HttpServletRequest request = mock(HttpServletRequest.class);
    MockHttpSession session = new MockHttpSession();
    session.invalidate();
    when(request.getSession(false)).thenReturn(session);

    assertThatThrownBy(() -> sessionHelper.requireSession(request))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage(ErrorDefinition.UNAUTHORIZED.description())
        .hasCauseInstanceOf(IllegalStateException.class);
    verify(request, never()).getSession(true);
    verify(request, never()).getSession();
  }

  @Test
  void requireAuthenticationReturnsStoredAuthentication() {
    MockHttpSession session = new MockHttpSession();
    UserResponseDto user =
        new UserResponseDto(
            1L, "investor@example.com", "investor", LocalDateTime.of(2026, 1, 1, 10, 0));
    BffAuthentication authentication = new BffAuthentication("access-token", "refresh-token", user);
    session.setAttribute(BffAuthentication.SESSION_ATTRIBUTE, authentication);

    assertThat(sessionHelper.requireAuthentication(session)).isSameAs(authentication);
  }

  @Test
  void requireAuthenticationRejectsMissingAuthenticationAttribute() {
    MockHttpSession session = new MockHttpSession();

    assertThatThrownBy(() -> sessionHelper.requireAuthentication(session))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage(ErrorDefinition.UNAUTHORIZED.description())
        .hasNoCause();
  }

  @Test
  void requireAuthenticationRejectsWrongAuthenticationAttributeType() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(BffAuthentication.SESSION_ATTRIBUTE, "not-bff-authentication");

    assertThatThrownBy(() -> sessionHelper.requireAuthentication(session))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage(ErrorDefinition.UNAUTHORIZED.description())
        .hasNoCause();
  }

  @Test
  void requireAuthenticationRejectsInvalidSessionBeforeReadingAuthentication() {
    HttpSession session = mock(HttpSession.class);
    IllegalStateException cause = new IllegalStateException("Session has been invalidated");
    when(session.getCreationTime()).thenThrow(cause);

    assertThatThrownBy(() -> sessionHelper.requireAuthentication(session))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage(ErrorDefinition.UNAUTHORIZED.description())
        .hasCause(cause);
    verify(session, never()).getAttribute(BffAuthentication.SESSION_ATTRIBUTE);
  }

  @Test
  void requireAuthenticationTranslatesSessionInvalidatedWhileReadingAuthentication() {
    HttpSession session = mock(HttpSession.class);
    IllegalStateException cause = new IllegalStateException("Session has been invalidated");
    when(session.getAttribute(BffAuthentication.SESSION_ATTRIBUTE)).thenThrow(cause);

    assertThatThrownBy(() -> sessionHelper.requireAuthentication(session))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage(ErrorDefinition.UNAUTHORIZED.description())
        .hasCause(cause);
  }

  @Test
  void requireValidSessionAcceptsValidSession() {
    MockHttpSession session = new MockHttpSession();

    assertThatCode(() -> sessionHelper.requireValidSession(session)).doesNotThrowAnyException();
    assertThat(session.isInvalid()).isFalse();
  }

  @Test
  void requireValidSessionTranslatesInvalidSessionAndPreservesCause() {
    HttpSession session = mock(HttpSession.class);
    IllegalStateException cause = new IllegalStateException("Session has been invalidated");
    when(session.getCreationTime()).thenThrow(cause);

    assertThatThrownBy(() -> sessionHelper.requireValidSession(session))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class)
        .hasMessage(ErrorDefinition.UNAUTHORIZED.description())
        .hasCause(cause);
  }

  @Test
  void invalidateSessionClearsSecurityContextAndInvalidatesSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("session-data", "value");
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated("investor", null, List.of()));
    SecurityContextHolder.setContext(context);

    sessionHelper.invalidateSession(session);

    assertThat(session.isInvalid()).isTrue();
    assertThat(SecurityContextHolder.getContext()).isNotSameAs(context);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    assertThatThrownBy(() -> session.getAttribute("session-data"))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void invalidateSessionClearsSecurityContextWhenSessionWasAlreadyInvalidated() {
    MockHttpSession session = new MockHttpSession();
    session.invalidate();
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated("investor", null, List.of()));
    SecurityContextHolder.setContext(context);

    assertThatCode(() -> sessionHelper.invalidateSession(session)).doesNotThrowAnyException();
    assertThat(SecurityContextHolder.getContext()).isNotSameAs(context);
    assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
  }
}
