package com.tychewealth.error.handler;

import static com.tychewealth.constants.ApiConstants.USER_BASE_URL;
import static com.tychewealth.constants.LogConstants.AUTH;
import static com.tychewealth.constants.LogConstants.ERROR_HANDLER_ACTION;
import static com.tychewealth.constants.LogConstants.RATE_LIMIT_ACTION;
import static com.tychewealth.constants.LogConstants.RATE_LIMIT_STORE_UNAVAILABLE_CONTEXT;
import static com.tychewealth.constants.LogConstants.RATE_LIMIT_STORE_UNAVAILABLE_MESSAGE;
import static com.tychewealth.constants.LogConstants.REQUEST_CONFLICT;
import static com.tychewealth.constants.LogConstants.REQUEST_CONFLICT_WITH_URI;
import static com.tychewealth.constants.LogConstants.SYSTEM;
import static com.tychewealth.constants.LogConstants.UNHANDLED_EXCEPTION_MESSAGE;
import static com.tychewealth.constants.SecurityConstants.CACHE_CONTROL_NO_STORE_HEADER_VALUE;
import static com.tychewealth.constants.SecurityConstants.PRAGMA_NO_CACHE_HEADER_VALUE;

import com.tychewealth.enums.UserMetricEnum;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.exception.EmailException;
import com.tychewealth.error.exception.UserException;
import com.tychewealth.monitoring.UserMetrics;
import com.tychewealth.ratelimit.RateLimitErrorHandler;
import com.tychewealth.ratelimit.support.AuthRateLimitKey;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

/**
 * Centralizes the translation of application and validation exceptions into HTTP responses.
 *
 * <p>Maps known domain and framework exceptions to their configured {@link ErrorDefinition},
 * preserves a consistent {@link ErrorResponse} structure, and applies no-store headers to error
 * responses. Unexpected failures are logged for diagnostics while the response exposes only a
 * generic description to avoid leaking internal implementation details.
 */
@Slf4j
@RestControllerAdvice
@AllArgsConstructor
public class ErrorHandler implements RateLimitErrorHandler {

  private final UserMetrics userMetrics;

  @Override
  public RuntimeException rateLimited(HttpServletRequest request) {
    return new ResponseStatusException(
        HttpStatus.TOO_MANY_REQUESTS, ErrorDefinition.RATE_LIMITED.getDescription());
  }

  @Override
  public RuntimeException storeUnavailable(
      HttpServletRequest request, String namespace, String clientKey, RuntimeException cause) {
    if (AuthRateLimitKey.AUTH_REFRESH.namespace().equals(namespace)) {
      return cause;
    }

    log.error(
        REQUEST_CONFLICT + RATE_LIMIT_STORE_UNAVAILABLE_CONTEXT,
        AUTH,
        RATE_LIMIT_ACTION,
        RATE_LIMIT_STORE_UNAVAILABLE_MESSAGE,
        request.getRequestURI(),
        namespace,
        clientKey,
        cause);
    return new ResponseStatusException(
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription());
  }

  @ExceptionHandler(AuthException.class)
  public ResponseEntity<ErrorResponse> handleAuthException(
      AuthException ex, HttpServletRequest request) {
    if (isUserRequest(request)) {
      userMetrics.incrementMetric(UserMetricEnum.UNAUTHORIZED);
    }
    return buildFromException(ex.getErrorDefinition(), ex.getHttpStatus());
  }

  @ExceptionHandler(UserException.class)
  public ResponseEntity<ErrorResponse> handleUserException(UserException ex) {
    return buildFromException(ex.getErrorDefinition(), ex.getHttpStatus());
  }

  @ExceptionHandler(EmailException.class)
  public ResponseEntity<ErrorResponse> handleEmailException(EmailException ex) {
    return buildFromException(ex.getErrorDefinition(), ex.getHttpStatus());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex) {
    String details =
        ex.getBindingResult().getFieldErrors().stream()
            .map(this::toFieldMessage)
            .collect(Collectors.joining("; "));

    return build(ErrorDefinition.GENERIC_VALIDATION_ERROR, HttpStatus.BAD_REQUEST, details);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex) {
    return build(ErrorDefinition.GENERIC_VALIDATION_ERROR, HttpStatus.BAD_REQUEST, ex.getMessage());
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(
      HttpMessageNotReadableException ex) {
    return build(
        ErrorDefinition.GENERIC_BAD_REQUEST,
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST.getDescription());
  }

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ErrorResponse> handleResponseStatusException(ResponseStatusException ex) {
    HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
    ErrorDefinition definition = mapResponseStatusException(ex, status);
    String description = ex.getReason() == null ? definition.getDescription() : ex.getReason();
    return build(definition, status, description);
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(
      DataIntegrityViolationException ex) {

    return build(
        ErrorDefinition.CONFLICT, HttpStatus.CONFLICT, ErrorDefinition.CONFLICT.getDescription());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorResponse> handleGenericException(
      Exception ex, HttpServletRequest request) {
    log.error(
        REQUEST_CONFLICT_WITH_URI,
        SYSTEM,
        ERROR_HANDLER_ACTION,
        UNHANDLED_EXCEPTION_MESSAGE,
        request == null ? "unknown" : request.getRequestURI(),
        ex);
    return build(
        ErrorDefinition.GENERIC_INTERNAL_ERROR,
        HttpStatus.INTERNAL_SERVER_ERROR,
        ErrorDefinition.GENERIC_INTERNAL_ERROR.getDescription());
  }

  private ResponseEntity<ErrorResponse> build(
      ErrorDefinition definition, HttpStatus status, String description) {
    ErrorResponse response =
        ErrorResponse.builder()
            .code(definition.getCode())
            .type(definition.getType())
            .description(
                description == null || description.isBlank()
                    ? definition.getDescription()
                    : description)
            .build();

    return ResponseEntity.status(status)
        .header(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE_HEADER_VALUE)
        .header(HttpHeaders.PRAGMA, PRAGMA_NO_CACHE_HEADER_VALUE)
        .body(response);
  }

  private ResponseEntity<ErrorResponse> buildFromException(
      ErrorDefinition errorDefinition, HttpStatus httpStatus) {
    ErrorDefinition definition =
        errorDefinition != null ? errorDefinition : ErrorDefinition.CONFLICT;
    HttpStatus status = httpStatus == null ? HttpStatus.CONFLICT : httpStatus;
    return build(definition, status, definition.getDescription());
  }

  private ErrorDefinition mapByStatus(HttpStatus status) {
    return switch (status) {
      case BAD_REQUEST -> ErrorDefinition.GENERIC_BAD_REQUEST;
      case UNAUTHORIZED -> ErrorDefinition.UNAUTHORIZED;
      case FORBIDDEN -> ErrorDefinition.FORBIDDEN;
      case NOT_FOUND -> ErrorDefinition.RESOURCE_NOT_FOUND;
      case CONFLICT -> ErrorDefinition.CONFLICT;
      case TOO_MANY_REQUESTS -> ErrorDefinition.RATE_LIMITED;
      default -> ErrorDefinition.GENERIC_INTERNAL_ERROR;
    };
  }

  private ErrorDefinition mapResponseStatusException(
      ResponseStatusException ex, HttpStatus status) {
    if (status == HttpStatus.SERVICE_UNAVAILABLE
        && ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription().equals(ex.getReason())) {
      return ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE;
    }
    return mapByStatus(status);
  }

  private String toFieldMessage(FieldError error) {
    String message =
        error.getDefaultMessage() == null ? "invalid value" : error.getDefaultMessage();
    if ("AssertTrue".equals(error.getCode())) {
      return message;
    }
    return error.getField() + ": " + message;
  }

  private boolean isUserRequest(HttpServletRequest request) {
    return request != null
        && request.getRequestURI() != null
        && request.getRequestURI().startsWith(USER_BASE_URL);
  }
}
