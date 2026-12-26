package com.tychewealth.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.tychewealth.auth.controller.impl.AuthApiController;
import com.tychewealth.auth.mapper.AuthMapper;
import com.tychewealth.auth.service.BffAuthenticationService;
import com.tychewealth.shared.session.BffSessionCookieHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

class AuthControllerTest {
  private final BffAuthenticationService authenticationService =
      mock(BffAuthenticationService.class);

  @Test
  void logoutExpiresOnlyTheBffSessionCookie() {
    HttpServletRequest request = mock(HttpServletRequest.class);
    AuthApiController controller =
        new AuthApiController(
            authenticationService, mock(AuthMapper.class), new BffSessionCookieHelper(false));

    ResponseEntity<Void> response = controller.logout(request);

    verify(authenticationService).logout(request);
    assertThat(response.getStatusCode().value()).isEqualTo(204);
    assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
        .contains("TYCHE_SESSION=")
        .contains("Max-Age=0")
        .contains("Path=/")
        .contains("HttpOnly")
        .contains("SameSite=Lax")
        .doesNotContain("trusted_device");
  }
}
