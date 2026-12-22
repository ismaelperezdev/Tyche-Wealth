package com.tychewealth.shared.error.handler;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

class ErrorHandlerTest {
  private final ErrorHandler handler = new ErrorHandler(new ObjectMapper());

  @Test
  void mapsMissingAuthenticationToTheUnauthorizedErrorDefinition() {
    var response = handler.handleAuthenticationFailure();

    assertThat(response.getStatusCode()).isEqualTo(ErrorDefinition.UNAUTHORIZED.status());
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getBody()).isEqualTo(ErrorResponse.from(ErrorDefinition.UNAUTHORIZED));
  }

  @Test
  void preservesStructuredDownstreamClientError() {
    HttpClientErrorException exception =
        responseException(
            HttpStatus.UNAUTHORIZED,
            """
            {"code":"TYCHE-101","type":"AUTH_LOGIN_INVALID_CREDENTIALS","description":"The provided login credentials are invalid"}
            """);

    var response = handler.handleDownstreamResponse(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getBody())
        .isEqualTo(
            new ErrorResponse(
                "TYCHE-101",
                "AUTH_LOGIN_INVALID_CREDENTIALS",
                "The provided login credentials are invalid"));
  }

  @Test
  void replacesMalformedDownstreamClientErrorWithSafeBffError() {
    HttpClientErrorException exception =
        responseException(HttpStatus.BAD_REQUEST, "internal downstream details");

    var response = handler.handleDownstreamResponse(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getBody())
        .isEqualTo(ErrorResponse.from(ErrorDefinition.DOWNSTREAM_REQUEST_REJECTED));
    assertThat(response.getBody().description()).doesNotContain("downstream");
  }

  @Test
  void hidesDownstreamServerErrorBody() {
    HttpServerErrorException exception =
        new HttpServerErrorException(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "Internal Server Error",
            HttpHeaders.EMPTY,
            "database password leaked".getBytes(StandardCharsets.UTF_8),
            StandardCharsets.UTF_8);

    var response = handler.handleDownstreamResponse(exception);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getBody())
        .isEqualTo(ErrorResponse.from(ErrorDefinition.DOWNSTREAM_FAILURE));
    assertThat(response.getBody().description())
        .doesNotContain("database password")
        .doesNotContain("downstream");
  }

  @Test
  void mapsDownstreamTimeoutAndAvailabilityFailures() {
    var timeout =
        handler.handleDownstreamAccessFailure(
            new ResourceAccessException("request timed out", new SocketTimeoutException()));
    var unavailable =
        handler.handleDownstreamAccessFailure(new ResourceAccessException("connection failed"));

    assertThat(timeout.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
    assertThat(timeout.getHeaders().getCacheControl()).contains("no-store");
    assertThat(timeout.getBody()).isEqualTo(ErrorResponse.from(ErrorDefinition.DOWNSTREAM_TIMEOUT));
    assertThat(unavailable.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(unavailable.getHeaders().getCacheControl()).contains("no-store");
    assertThat(unavailable.getBody())
        .isEqualTo(ErrorResponse.from(ErrorDefinition.DOWNSTREAM_UNAVAILABLE));
  }

  @Test
  void mapsUnexpectedDownstreamClientFailureToGenericBffError() {
    var response =
        handler.handleDownstreamClientFailure(
            new RestClientException("downstream response contained sensitive data"));

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
    assertThat(response.getHeaders().getCacheControl()).contains("no-store");
    assertThat(response.getBody())
        .isEqualTo(ErrorResponse.from(ErrorDefinition.DOWNSTREAM_FAILURE));
    assertThat(response.getBody().description())
        .doesNotContain("downstream")
        .doesNotContain("sensitive data");
  }

  private HttpClientErrorException responseException(HttpStatus status, String body) {
    return new HttpClientErrorException(
        status,
        status.getReasonPhrase(),
        HttpHeaders.EMPTY,
        body.getBytes(StandardCharsets.UTF_8),
        StandardCharsets.UTF_8);
  }
}
