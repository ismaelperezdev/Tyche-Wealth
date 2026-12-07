package com.tychewealth.error.handler;

import static com.tychewealth.constants.ApiConstants.PORTFOLIO_BASE_URL;
import static com.tychewealth.constants.CommonConstants.ERROR;
import static com.tychewealth.constants.CommonConstants.ERROR_PLACEHOLDER;
import static com.tychewealth.constants.CommonConstants.EXPECTED;
import static com.tychewealth.constants.CommonConstants.GET;
import static com.tychewealth.constants.CommonConstants.NAME;
import static com.tychewealth.constants.CommonConstants.NAME_PLACEHOLDER;
import static com.tychewealth.constants.CommonConstants.RECEIVED;
import static com.tychewealth.constants.SecurityConstants.CACHE_CONTROL_NO_STORE_HEADER_VALUE;
import static com.tychewealth.constants.SecurityConstants.PRAGMA_NO_CACHE_HEADER_VALUE;
import static com.tychewealth.constants.TestConstants.TEST_PORTFOLIO_NAME_CORE;
import static com.tychewealth.constants.TestConstants.TEST_PORTFOLIO_NAME_RETIREMENT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.tychewealth.error.exception.AssetImportException;
import com.tychewealth.error.exception.AuthException;
import com.tychewealth.error.exception.PortfolioException;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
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

  private static final String TEST_DESCRIPTION_TEMPLATE =
      NAME_PLACEHOLDER + ": " + ERROR_PLACEHOLDER;
  private static final String TEST_OBJECT_NAME = "request";
  private static final String TEST_INVALID_ENUM_MESSAGE = "Cannot deserialize enum";
  private static final String TEST_INVALID_NUMBER = "abc";
  private static final String TEST_INVALID_NUMBER_MESSAGE = "Expected a number";
  private static final String TEST_PRIVATE_DETAILS = "private details";
  private static final String TEST_ROOT_CAUSE_MESSAGE = "root cause";
  private static final String TEST_DEPENDENCY_UNAVAILABLE_MESSAGE = "Other dependency unavailable";
  private static final String EXPECTED_CONFLICT_DESCRIPTION =
      "The operation conflicts with current state";
  private static final String EXPECTED_INTERNAL_ERROR_DESCRIPTION = "An unexpected error occurred";
  private static final String EXPECTED_VALIDATION_DESCRIPTION = "Request validation failed";
  private static final String EXPECTED_FORBIDDEN_DESCRIPTION =
      "You do not have permission to perform this action";
  private static final String EXPECTED_BAD_REQUEST_PREFIX = "The request is invalid: ";

  private final ErrorHandler errorHandler = new ErrorHandler();

  @Test
  void mapsPortfolioExceptionAndResolvesName() {
    var exception =
        PortfolioException.of(
            ErrorDefinition.PORTFOLIO_NAME_CONFLICT,
            Map.of(NAME, TEST_PORTFOLIO_NAME_RETIREMENT),
            HttpStatus.CONFLICT);

    assertResponse(
        errorHandler.handlePortfolioException(exception),
        HttpStatus.CONFLICT,
        ErrorDefinition.PORTFOLIO_NAME_CONFLICT,
        "A portfolio with name '"
            + TEST_PORTFOLIO_NAME_RETIREMENT
            + "' already exists for this user");
  }

  @Test
  void mapsAssetImportExceptionAndPreservesResolvedLimits() {
    var exception =
        AssetImportException.of(
            ErrorDefinition.ATTACHMENT_PAGE_LIMIT_EXCEEDED,
            Map.of(EXPECTED, "10", RECEIVED, "15"),
            HttpStatus.PAYLOAD_TOO_LARGE);

    assertResponse(
        errorHandler.handleAssetImportException(exception),
        HttpStatus.PAYLOAD_TOO_LARGE,
        ErrorDefinition.ATTACHMENT_PAGE_LIMIT_EXCEEDED,
        "The attachment exceeds the maximum allowed page count. Maximum: 10. Received: 15");
  }

  @Test
  void mapsAuthException() {
    assertResponse(
        errorHandler.handleAuthException(
            AuthException.of(ErrorDefinition.FORBIDDEN, null, HttpStatus.FORBIDDEN)),
        HttpStatus.FORBIDDEN,
        ErrorDefinition.FORBIDDEN,
        EXPECTED_FORBIDDEN_DESCRIPTION);
  }

  @ParameterizedTest
  @MethodSource("descriptionFallbacks")
  void resolvesMissingDescriptionsAndMetadata(
      String message, Map<String, String> metadata, String expectedDescription) {
    // Domain constructors resolve descriptions first; mock to exercise the handler's own fallback.
    var exception = mock(PortfolioException.class);
    when(exception.getErrorDefinition()).thenReturn(ErrorDefinition.PORTFOLIO_NAME_CONFLICT);
    when(exception.getHttpStatus()).thenReturn(HttpStatus.CONFLICT);
    when(exception.getMessage()).thenReturn(message);
    when(exception.getDescription()).thenReturn(metadata);

    assertResponse(
        errorHandler.handlePortfolioException(exception),
        HttpStatus.CONFLICT,
        ErrorDefinition.PORTFOLIO_NAME_CONFLICT,
        expectedDescription);
  }

  private static Stream<Arguments> descriptionFallbacks() {
    return Stream.of(
        Arguments.of(null, null, "A portfolio with name '' already exists for this user"),
        Arguments.of("", Map.of(), "A portfolio with name '' already exists for this user"),
        Arguments.of(
            "   ",
            Map.of(NAME, TEST_PORTFOLIO_NAME_CORE),
            "A portfolio with name '"
                + TEST_PORTFOLIO_NAME_CORE
                + "' already exists for this user"),
        Arguments.of(
            TEST_DESCRIPTION_TEMPLATE,
            Map.of(NAME, TEST_PORTFOLIO_NAME_CORE, ERROR, "duplicate"),
            TEST_PORTFOLIO_NAME_CORE + ": duplicate"),
        Arguments.of(
            TEST_DESCRIPTION_TEMPLATE,
            Map.of(NAME, TEST_PORTFOLIO_NAME_CORE),
            TEST_PORTFOLIO_NAME_CORE + ": "),
        Arguments.of(TEST_DESCRIPTION_TEMPLATE, Map.of(ERROR, "duplicate"), ": duplicate"),
        Arguments.of(TEST_DESCRIPTION_TEMPLATE, null, ": "));
  }

  @Test
  void formatsValidationFieldErrorsIncludingMissingMessages() {
    var errors = new BeanPropertyBindingResult(new Object(), TEST_OBJECT_NAME);
    errors.addError(new FieldError(TEST_OBJECT_NAME, "name", "must not be blank"));
    errors.addError(new FieldError(TEST_OBJECT_NAME, "amount", null));
    var exception = new MethodArgumentNotValidException(mock(MethodParameter.class), errors);

    assertResponse(
        errorHandler.handleMethodArgumentNotValid(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR,
        "name: must not be blank; amount: invalid value");
  }

  @Test
  void usesDefaultValidationDescriptionWithoutFieldErrors() {
    var exception =
        new MethodArgumentNotValidException(
            mock(MethodParameter.class),
            new BeanPropertyBindingResult(new Object(), TEST_OBJECT_NAME));

    assertResponse(
        errorHandler.handleMethodArgumentNotValid(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR,
        EXPECTED_VALIDATION_DESCRIPTION);
  }

  @Test
  void mapsConstraintViolationDetails() {
    assertResponse(
        errorHandler.handleConstraintViolation(
            new ConstraintViolationException("amount: must be positive", Set.of())),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR,
        "amount: must be positive");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "   ")
  void usesDefaultValidationDescriptionForMissingConstraintDetails(String message) {
    assertResponse(
        errorHandler.handleConstraintViolation(new ConstraintViolationException(message, Set.of())),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_VALIDATION_ERROR,
        EXPECTED_VALIDATION_DESCRIPTION);
  }

  @Test
  void describesInvalidEnumValueAndAvailableOptions() {
    var cause =
        InvalidFormatException.from(null, TEST_INVALID_ENUM_MESSAGE, "OTHER", TestOption.class);
    cause.prependPath(new Object(), "option");

    assertBadRequest(
        cause,
        "The option 'OTHER' is not available for field 'option'. Available options: FIRST, SECOND");
  }

  @Test
  void describesNullEnumValueWithoutFieldPath() {
    var cause =
        InvalidFormatException.from(null, TEST_INVALID_ENUM_MESSAGE, null, TestOption.class);

    assertBadRequest(
        cause,
        "The option 'null' is not available for field 'unknown'. Available options: FIRST, SECOND");
  }

  @Test
  void preservesOriginalInvalidFormatMessageForNonEnumTypes() {
    assertBadRequest(
        InvalidFormatException.from(
            null, TEST_INVALID_NUMBER_MESSAGE, TEST_INVALID_NUMBER, Integer.class),
        TEST_INVALID_NUMBER_MESSAGE);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "   ")
  void suppliesFallbackForInvalidFormatWithoutOriginalMessage(String message) {
    assertBadRequest(
        InvalidFormatException.from(null, message, TEST_INVALID_NUMBER, null),
        "invalid request payload");
  }

  @Test
  void usesMostSpecificCauseMessageForUnreadableBody() {
    assertBadRequest(
        new IllegalArgumentException("outer", new IllegalStateException(TEST_ROOT_CAUSE_MESSAGE)),
        TEST_ROOT_CAUSE_MESSAGE);
  }

  @Test
  void usesWrapperMessageWhenCauseHasNoMessage() {
    var exception =
        new HttpMessageNotReadableException(
            "wrapper details",
            new IllegalArgumentException(),
            new MockHttpInputMessage(new byte[0]));

    assertResponse(
        errorHandler.handleHttpMessageNotReadable(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST,
        "The request is invalid: wrapper details");
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = "   ")
  void suppliesFallbackWhenUnreadableBodyHasNoUsefulMessage(String message) {
    var exception =
        new HttpMessageNotReadableException(
            message, new IllegalArgumentException(), new MockHttpInputMessage(new byte[0]));

    assertResponse(
        errorHandler.handleHttpMessageNotReadable(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST,
        "The request is invalid: unknown bad request");
  }

  @Test
  void hidesDataIntegrityDetails() {
    assertResponse(
        errorHandler.handleDataIntegrityViolation(
            new DataIntegrityViolationException("private SQL and constraint details")),
        HttpStatus.CONFLICT,
        ErrorDefinition.CONFLICT,
        EXPECTED_CONFLICT_DESCRIPTION);
  }

  @ParameterizedTest
  @MethodSource("responseStatusMappings")
  void mapsResponseStatusAndUsesDefaultDescription(
      HttpStatus status, ErrorDefinition definition, String description) {
    assertResponse(
        errorHandler.handleResponseStatusException(new ResponseStatusException(status)),
        status,
        definition,
        description);
  }

  private static Stream<Arguments> responseStatusMappings() {
    return Stream.of(
        Arguments.of(
            HttpStatus.BAD_REQUEST,
            ErrorDefinition.GENERIC_BAD_REQUEST,
            EXPECTED_BAD_REQUEST_PREFIX),
        Arguments.of(
            HttpStatus.UNAUTHORIZED, ErrorDefinition.UNAUTHORIZED, "Authentication is required"),
        Arguments.of(
            HttpStatus.FORBIDDEN, ErrorDefinition.FORBIDDEN, EXPECTED_FORBIDDEN_DESCRIPTION),
        Arguments.of(HttpStatus.CONFLICT, ErrorDefinition.CONFLICT, EXPECTED_CONFLICT_DESCRIPTION),
        Arguments.of(
            HttpStatus.TOO_MANY_REQUESTS, ErrorDefinition.RATE_LIMITED, "Too many requests"),
        Arguments.of(
            HttpStatus.NOT_FOUND,
            ErrorDefinition.GENERIC_INTERNAL_ERROR,
            EXPECTED_INTERNAL_ERROR_DESCRIPTION),
        Arguments.of(
            HttpStatus.INTERNAL_SERVER_ERROR,
            ErrorDefinition.GENERIC_INTERNAL_ERROR,
            EXPECTED_INTERNAL_ERROR_DESCRIPTION),
        Arguments.of(
            HttpStatus.SERVICE_UNAVAILABLE,
            ErrorDefinition.GENERIC_INTERNAL_ERROR,
            EXPECTED_INTERNAL_ERROR_DESCRIPTION));
  }

  @Test
  void preservesExplicitResponseStatusReason() {
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid selection")),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST,
        "Invalid selection");
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "   "})
  void suppliesDefaultDescriptionForBlankResponseStatusReason(String reason) {
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.CONFLICT, reason)),
        HttpStatus.CONFLICT,
        ErrorDefinition.CONFLICT,
        EXPECTED_CONFLICT_DESCRIPTION);
  }

  @Test
  void mapsRateLimitBackendUnavailableToSpecificError() {
    String reason = ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription();
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, reason)),
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE,
        reason);
  }

  @Test
  void doesNotMapOtherServiceUnavailableReasonsToRateLimitError() {
    assertResponse(
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE, TEST_DEPENDENCY_UNAVAILABLE_MESSAGE)),
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorDefinition.GENERIC_INTERNAL_ERROR,
        TEST_DEPENDENCY_UNAVAILABLE_MESSAGE);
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
  void hidesUnexpectedFailureDetails() {
    assertResponse(
        errorHandler.handleGenericException(
            new IllegalStateException(TEST_PRIVATE_DETAILS),
            new MockHttpServletRequest(GET, PORTFOLIO_BASE_URL)),
        HttpStatus.INTERNAL_SERVER_ERROR,
        ErrorDefinition.GENERIC_INTERNAL_ERROR,
        EXPECTED_INTERNAL_ERROR_DESCRIPTION);
  }

  @Test
  void handlesUnexpectedFailureWithoutRequest() {
    assertResponse(
        errorHandler.handleGenericException(new RuntimeException(TEST_PRIVATE_DETAILS), null),
        HttpStatus.INTERNAL_SERVER_ERROR,
        ErrorDefinition.GENERIC_INTERNAL_ERROR,
        EXPECTED_INTERNAL_ERROR_DESCRIPTION);
  }

  private void assertBadRequest(Throwable cause, String details) {
    var exception =
        new HttpMessageNotReadableException(
            "invalid body", cause, new MockHttpInputMessage(new byte[0]));
    assertResponse(
        errorHandler.handleHttpMessageNotReadable(exception),
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST,
        EXPECTED_BAD_REQUEST_PREFIX + details);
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

  private enum TestOption {
    FIRST,
    SECOND
  }
}
