package com.tychewealth.shared.session;

import static org.assertj.core.api.Assertions.assertThat;

import com.tychewealth.shared.config.BffSecurityConfiguration;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.security.controller.CsrfTokenController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    classes = SessionCapacityIntegrationTest.TestApplication.class)
@TestPropertySource(
    properties = {"app.session.max-sessions=1", "server.servlet.session.cookie.secure=false"})
class SessionCapacityIntegrationTest {
  @Autowired private TestRestTemplate restTemplate;

  @Test
  void tomcatRejectsNewSessionAtLimitWithBffErrorAndKeepsExistingSessionUsable() {
    ResponseEntity<String> firstResponse =
        restTemplate.getForEntity(CsrfTokenController.PATH, String.class);
    String sessionCookie = sessionCookie(firstResponse);

    ResponseEntity<String> existingSessionResponse =
        restTemplate.exchange(
            CsrfTokenController.PATH,
            HttpMethod.GET,
            new HttpEntity<>(headersWithCookie(sessionCookie)),
            String.class);
    ResponseEntity<String> atCapacityResponse =
        restTemplate.getForEntity(CsrfTokenController.PATH, String.class);

    assertThat(firstResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(existingSessionResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(atCapacityResponse.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(atCapacityResponse.getBody()).contains("\"code\":\"BFF-003\"");
  }

  private String sessionCookie(ResponseEntity<String> response) {
    String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
    assertThat(setCookie).isNotBlank();
    return setCookie.split(";", 2)[0];
  }

  private HttpHeaders headersWithCookie(String cookie) {
    HttpHeaders headers = new HttpHeaders();
    headers.add(HttpHeaders.COOKIE, cookie);
    return headers;
  }

  @SpringBootConfiguration
  @EnableAutoConfiguration
  @Import({BffSecurityConfiguration.class, ErrorHandler.class, CsrfTokenController.class})
  static class TestApplication {}
}
