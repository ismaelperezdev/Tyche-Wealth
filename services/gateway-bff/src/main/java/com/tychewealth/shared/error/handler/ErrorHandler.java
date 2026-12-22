package com.tychewealth.shared.error.handler;

import static com.tychewealth.shared.logging.LogConstants.DOWNSTREAM;
import static com.tychewealth.shared.logging.LogConstants.GENERIC_BFF_ERROR_FALLBACK;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Writes the BFF's stable JSON error response for filter and downstream failures. */
@RestControllerAdvice
@Slf4j
public class ErrorHandler {
  private final ObjectMapper objectMapper;

  public ErrorHandler(ObjectMapper objectMapper) {
    this.objectMapper = Objects.requireNonNull(objectMapper);
  }

  public void handle(HttpServletResponse response, ErrorDefinition definition) throws IOException {
    response.setStatus(definition.status().value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
    objectMapper.writeValue(response.getOutputStream(), ErrorResponse.from(definition));
  }

  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ErrorResponse> handleAuthenticationFailure() {
    return errorResponse(
        ErrorResponse.from(ErrorDefinition.UNAUTHORIZED), ErrorDefinition.UNAUTHORIZED.status());
  }

  @ExceptionHandler(RestClientResponseException.class)
  public ResponseEntity<ErrorResponse> handleDownstreamResponse(
      RestClientResponseException exception) {
    HttpStatusCode downstreamStatus = exception.getStatusCode();
    if (downstreamStatus.is4xxClientError()) {
      return errorResponse(
          parseDownstreamError(exception.getResponseBodyAsByteArray()), downstreamStatus);
    }

    return errorResponse(
        ErrorResponse.from(ErrorDefinition.DOWNSTREAM_FAILURE), HttpStatus.BAD_GATEWAY);
  }

  @ExceptionHandler(ResourceAccessException.class)
  public ResponseEntity<ErrorResponse> handleDownstreamAccessFailure(
      ResourceAccessException exception) {
    if (containsTimeout(exception)) {
      return errorResponse(
          ErrorResponse.from(ErrorDefinition.DOWNSTREAM_TIMEOUT),
          ErrorDefinition.DOWNSTREAM_TIMEOUT.status());
    }

    return errorResponse(
        ErrorResponse.from(ErrorDefinition.DOWNSTREAM_UNAVAILABLE),
        ErrorDefinition.DOWNSTREAM_UNAVAILABLE.status());
  }

  @ExceptionHandler(RestClientException.class)
  public ResponseEntity<ErrorResponse> handleDownstreamClientFailure(
      RestClientException exception) {
    log.warn(
        "{} client failed; {} ({})",
        DOWNSTREAM,
        GENERIC_BFF_ERROR_FALLBACK,
        exception.getClass().getSimpleName());
    return errorResponse(
        ErrorResponse.from(ErrorDefinition.DOWNSTREAM_FAILURE),
        ErrorDefinition.DOWNSTREAM_FAILURE.status());
  }

  private ErrorResponse parseDownstreamError(byte[] responseBody) {
    try {
      var body = objectMapper.readTree(responseBody);
      String code = textField(body, "code");
      String type = textField(body, "type");
      String description = textField(body, "description");
      if (code != null && type != null && description != null) {
        return new ErrorResponse(code, type, description);
      }
    } catch (IOException exception) {
      log.warn(
          "{} error response could not be parsed; {} ({})",
          DOWNSTREAM,
          GENERIC_BFF_ERROR_FALLBACK,
          exception.getClass().getSimpleName());
      return ErrorResponse.from(ErrorDefinition.DOWNSTREAM_REQUEST_REJECTED);
    }

    log.warn(
        "{} error response was missing expected fields; {}",
        DOWNSTREAM,
        GENERIC_BFF_ERROR_FALLBACK);
    return ErrorResponse.from(ErrorDefinition.DOWNSTREAM_REQUEST_REJECTED);
  }

  private String textField(JsonNode body, String fieldName) {
    var value = body == null ? null : body.get(fieldName);
    if (value == null || !value.isTextual() || value.asText().isBlank()) {
      return null;
    }
    return value.asText();
  }

  private boolean containsTimeout(Throwable throwable) {
    for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
      if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
        return true;
      }
    }
    return false;
  }

  private ResponseEntity<ErrorResponse> errorResponse(
      ErrorResponse errorResponse, HttpStatusCode status) {
    return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(errorResponse);
  }
}
