package com.tychewealth.portfolio;

import static com.tychewealth.constants.AuthApiTestConstants.TEST_EMAIL;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_USERNAME;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_CREATED_AT;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ID;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_REFRESH_TOKEN;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import java.util.List;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;

public final class PortfolioTestHelper {

  private PortfolioTestHelper() {}

  public static MockHttpSession authenticatedSession() {
    var session = new MockHttpSession();
    var user = new UserResponseDto(TEST_USER_ID, TEST_EMAIL, TEST_USERNAME, TEST_USER_CREATED_AT);
    session.setAttribute(
        BffAuthentication.SESSION_ATTRIBUTE,
        new BffAuthentication(TEST_USER_ACCESS_TOKEN, TEST_USER_REFRESH_TOKEN, user));
    return session;
  }

  public static MockHttpSession authenticatedSession(BffSessionLifetime sessionLifetime) {
    var session = authenticatedSession();
    sessionLifetime.recordAuthentication(session);
    var securityContext = SecurityContextHolder.createEmptyContext();
    securityContext.setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(TEST_EMAIL, null, List.of()));
    session.setAttribute(
        HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY, securityContext);
    return session;
  }

  public static MockHttpServletRequest requestFor(MockHttpSession session) {
    var request = new MockHttpServletRequest();
    request.setSession(session);
    return request;
  }
}
