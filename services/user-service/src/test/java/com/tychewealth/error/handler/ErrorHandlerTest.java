package com.tychewealth.error.handler;

import static com.tychewealth.constants.ApiConstants.USER_BASE_URL;
import static com.tychewealth.constants.SecurityConstants.CACHE_CONTROL_NO_STORE_HEADER_VALUE;
import static com.tychewealth.constants.SecurityConstants.PRAGMA_NO_CACHE_HEADER_VALUE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.tychewealth.enums.UserMetricEnum;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.exception.EmailException;
import com.tychewealth.error.exception.UserException;
import com.tychewealth.monitoring.UserMetrics;
import com.tychewealth.ratelimit.support.AuthRateLimitKey;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;

class ErrorHandlerTest {

  private final UserMetrics userMetrics = mock(UserMetrics.class);
  private final ErrorHandler errorHandler = new ErrorHandler(userMetrics);

  @Test
  void mapsRateLimitBackendUnavailableToSpecificError() {
    var exception =
        new ResponseStatusException(
            HttpStatus.SERVICE_UNAVAILABLE,
            ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription());

    assertResponse(
        errorHandler.handleResponseStatusException(exception),
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE);
  }

  @Test
  void rateLimitedProducesTooManyRequestsResponse() {
    var exception =
        assertInstanceOf(
            ResponseStatusException.class, errorHandler.rateLimited(new MockHttpServletRequest()));

    assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
    assertEquals(ErrorDefinition.RATE_LIMITED.getDescription(), exception.getReason());
    assertResponse(
        errorHandler.handleResponseStatusException(exception),
        HttpStatus.TOO_MANY_REQUESTS,
        ErrorDefinition.RATE_LIMITED);
    verifyNoInteractions(userMetrics);
  }

  @ParameterizedTest
  @EnumSource(
      value = AuthRateLimitKey.class,
      names = "AUTH_REFRESH",
      mode = EnumSource.Mode.EXCLUDE)
  void storeUnavailableMapsNonRefreshPoliciesToServiceUnavailable(AuthRateLimitKey key) {
    var cause = new IllegalStateException("private Redis connection details");
    var request = new MockHttpServletRequest("POST", "/auth/login");

    var exception =
        assertInstanceOf(
            ResponseStatusException.class,
            errorHandler.storeUnavailable(request, key.namespace(), "client-key", cause));

    assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
    assertEquals(
        ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription(), exception.getReason());
    assertResponse(
        errorHandler.handleResponseStatusException(exception),
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE);
    verifyNoInteractions(userMetrics);
  }

  @Test
  void storeUnavailablePreservesOriginalRefreshFailure() {
    var cause = new IllegalStateException("Redis unavailable");

    assertSame(
        cause,
        errorHandler.storeUnavailable(
            new MockHttpServletRequest(),
            AuthRateLimitKey.AUTH_REFRESH.namespace(),
            "client-key",
            cause));
    verifyNoInteractions(userMetrics);
  }

  @Test
  void mapsAuthExceptionAndRecordsUnauthorizedMetricForUserRequest() {
    var exception =
        AuthException.of(
            ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS, null, HttpStatus.UNAUTHORIZED);

    assertResponse(
        errorHandler.handleAuthException(
            exception, new MockHttpServletRequest("GET", USER_BASE_URL + "/me")),
        HttpStatus.UNAUTHORIZED,
        ErrorDefinition.AUTH_LOGIN_INVALID_CREDENTIALS);
    verify(userMetrics).incrementMetric(UserMetricEnum.UNAUTHORIZED);
    verifyNoMoreInteractions(userMetrics);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = {"/tyche-wealth/user-service/v1/auth/login", "/actuator/health"})
  void authExceptionDoesNotRecordUserMetricForOtherUris(String uri) {
    var request = mock(HttpServletRequest.class);
    when(request.getRequestURI()).thenReturn(uri);

    assertResponse(
        errorHandler.handleAuthException(
            AuthException.of(ErrorDefinition.UNAUTHORIZED, null, HttpStatus.UNAUTHORIZED), request),
        HttpStatus.UNAUTHORIZED,
        ErrorDefinition.UNAUTHORIZED);
    verifyNoInteractions(userMetrics);
  }

  @Test
  void authExceptionAcceptsMissingRequest() {
    assertResponse(
        errorHandler.handleAuthException(
            AuthException.of(ErrorDefinition.UNAUTHORIZED, null, HttpStatus.UNAUTHORIZED), null),
        HttpStatus.UNAUTHORIZED,
        ErrorDefinition.UNAUTHORIZED);
    verifyNoInteractions(userMetrics);
  }

  @Test
  void mapsUserException() {
    assertResponse(
        errorHandler.handleUserException(
            UserException.of(ErrorDefinition.USER_NOT_FOUND, null, HttpStatus.NOT_FOUND)),
        HttpStatus.NOT_FOUND,
        ErrorDefinition.USER_NOT_FOUND);
    verifyNoInteractions(userMetrics);
  }

  @Test
  void mapsEmailException() {
    assertResponse(
        errorHandler.handleEmailException(
            EmailException.of(ErrorDefinition.EMAIL_DELIVERY_FAILED, null, HttpStatus.BAD_GATEWAY)),
        HttpStatus.BAD_GATEWAY,
        ErrorDefinition.EMAIL_DELIVERY_FAILED);
    verifyNoInteractions(userMetrics);
  }

  @ParameterizedTest
  @MethodSource("missingDomainErrorValues")
  void suppliesFallbacksForMissingDomainDefinitionOrStatus(
      ErrorDefinition definition,
      HttpStatus status,
      ErrorDefinition expectedDefinition,
      HttpStatus expectedStatus) {
    // Constructors normalize nulls; mock the exception to exercise the handler's own fallbacks.
    var exception = mock(UserException.class);
    when(exception.getErrorDefinition()).thenReturn(definition);
    when(exception.getHttpStatus()).thenReturn(status);

    assertResponse(errorHandler.handleUserException(exception), expectedStatus, expectedDefinition);
  }

  private static Stream<Arguments> missingDomainErrorValues() {
    return Stream.of(
        Arguments.of(null, null, ErrorDefinition.CONFLICT, HttpStatus.CONFLICT),
        Arguments.of(
            null, HttpStatus.BAD_REQUEST, ErrorDefinition.CONFLICT, HttpStatus.BAD_REQUEST),
        Arguments.of(
            ErrorDefinition.USER_NOT_FOUND,
            null,
            ErrorDefinition.USER_NOT_FOUND,
            HttpStatus.CONFLICT));
  }

  @Test
  void formatsFieldErrorsAndKeepsAssertTrueMessageWithoutFieldPrefix() {
    var errors = new BeanPropertyBindingResult(new Object(), "request");
    errors.addError(new FieldError("request", "email", "must be valid"));
    errors.addError(new FieldError("request", "password", null));
    errors.addError(
        new FieldError(
            "request",
            "passwordsMatch",
            null,
            false,
            new String[] {"AssertTrue"},
            null,
            "Passwords must match"));
    var exception = new MethodArgumentNotValidException(mock(MethodParameter.class), errors);

    assertResponse(
        errorHandler.handleMethodArgumentNotValid(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR,
        "email: must be valid; password: invalid value; Passwords must match");
  }

  @Test
  void usesDefaultValidationDescriptionWhenThereAreNoFieldErrors() {
    var exception =
        new MethodArgumentNotValidException(
            mock(MethodParameter.class), new BeanPropertyBindingResult(new Object(), "request"));

    assertResponse(
        errorHandler.handleMethodArgumentNotValid(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR);
  }

  @Test
  void mapsConstraintViolationDetails() {
    assertResponse(
        errorHandler.handleConstraintViolation(
            new ConstraintViolationException("email: must be valid", Set.of())),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR,
        "email: must be valid");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "   ")
  void fallsBackToValidationDescriptionForMissingConstraintDetails(String message) {
    assertResponse(
        errorHandler.handleConstraintViolation(new ConstraintViolationException(message, Set.of())),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR);
  }

  @Test
  void hidesUnreadableRequestBodyDetails() {
    var exception =
        new HttpMessageNotReadableException(
            "private parser details", new MockHttpInputMessage(new byte[0]));

    assertResponse(
        errorHandler.handleHttpMessageNotReadable(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST);
  }

  @ParameterizedTest
  @MethodSource("responseStatusMappings")
  void mapsHttpStatusAndSuppliesDefaultDescription(HttpStatus status, ErrorDefinition definition) {
    assertResponse(
        errorHandler.handleResponseStatusException(new ResponseStatusException(status)),
        status,
        definition);
  }

  private static Stream<Arguments> responseStatusMappings() {
    return Stream.of(
        Arguments.of(HttpStatus.BAD_REQUEST, ErrorDefinition.GENERIC_BAD_REQUEST),
        Arguments.of(HttpStatus.UNAUTHORIZED, ErrorDefinition.UNAUTHORIZED),
        Arguments.of(HttpStatus.FORBIDDEN, ErrorDefinition.FORBIDDEN),
        Arguments.of(HttpStatus.NOT_FOUND, ErrorDefinition.RESOURCE_NOT_FOUND),
        Arguments.of(HttpStatus.CONFLICT, ErrorDefinition.CONFLICT),
        Arguments.of(HttpStatus.TOO_MANY_REQUESTS, ErrorDefinition.RATE_LIMITED),
        Arguments.of(HttpStatus.INTERNAL_SERVER_ERROR, ErrorDefinition.GENERIC_INTERNAL_ERROR),
        Arguments.of(HttpStatus.SERVICE_UNAVAILABLE, ErrorDefinition.GENERIC_INTERNAL_ERROR));
  }

  @Test
  void preservesExplicitResponseStatusReason() {
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Specific resource is missing")),
        HttpStatus.NOT_FOUND,
        ErrorDefinition.RESOURCE_NOT_FOUND,
        "Specific resource is missing");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  void usesDefaultDescriptionForBlankResponseStatusReason(String reason) {
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.BAD_REQUEST, reason)),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST);
  }

  @Test
  void doesNotMapOtherServiceUnavailableReasonsToRateLimitError() {
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, "Other dependency unavailable")),
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorDefinition.GENERIC_INTERNAL_ERROR,
        "Other dependency unavailable");
  }

  @Test
  void rateLimitBackendReasonDoesNotOverrideOtherStatuses() {
    String reason = ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription();
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.BAD_REQUEST, reason)),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST,
        reason);
  }

  @Test
  void hidesDataIntegrityDetails() {
    assertResponse(
        errorHandler.handleDataIntegrityViolation(
            new DataIntegrityViolationException("private constraint and SQL details")),
        HttpStatus.CONFLICT,
        ErrorDefinition.CONFLICT);
  }

  @Test
  void hidesUnexpectedFailureDetails() {
    assertResponse(
        errorHandler.handleGenericException(
            new IllegalStateException("private implementation details"),
            new MockHttpServletRequest("GET", USER_BASE_URL + "/me")),
        HttpStatus.INTERNAL_SERVER_ERROR,
        ErrorDefinition.GENERIC_INTERNAL_ERROR);
    verifyNoInteractions(userMetrics);
  }

  @Test
  void handlesUnexpectedFailureWithoutRequest() {
    assertResponse(
        errorHandler.handleGenericException(new RuntimeException("private details"), null),
        HttpStatus.INTERNAL_SERVER_ERROR,
        ErrorDefinition.GENERIC_INTERNAL_ERROR);
  }

  private void assertResponse(
      ResponseEntity<ErrorResponse> response, HttpStatus status, ErrorDefinition definition) {
    assertResponse(response, status, definition, definition.getDescription());
  }

  private void assertResponse(
      ResponseEntity<ErrorResponse> response,
      HttpStatus status,
      ErrorDefinition definition,
      String description) {
    assertEquals(status, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(definition.getCode(), response.getBody().getCode());
    assertEquals(definition.getType(), response.getBody().getType());
    assertEquals(description, response.getBody().getDescription());
    assertEquals(
        CACHE_CONTROL_NO_STORE_HEADER_VALUE,
        response.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
    assertEquals(PRAGMA_NO_CACHE_HEADER_VALUE, response.getHeaders().getFirst(HttpHeaders.PRAGMA));
  }
}
