package com.tychewealth.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tychewealth.auth.mapper.AuthMapper;
import com.tychewealth.auth.service.BffAuthenticationService;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

class AuthControllerTest {
  private final BffAuthenticationService authenticationService =
      mock(BffAuthenticationService.class);

  @Test
  void logoutExpiresOnlyTheBffSessionCookie() {
    HttpServletRequest request = mock(HttpServletRequest.class);
    when(authenticationService.logout(request))
        .thenReturn(ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    AuthController controller =
        new AuthController(authenticationService, mock(AuthMapper.class), false);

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
