package com.tychewealth.error;

import static com.tychewealth.constants.TestConstants.EXCHANGE_RATE_TEST_DATE;
import static com.tychewealth.constants.TestConstants.GBP_CURRENCY;
import static com.tychewealth.constants.TestConstants.USD_CURRENCY;
import static org.assertj.core.api.Assertions.assertThat;

import com.tychewealth.error.exception.ExchangeRateDataInconsistencyException;
import com.tychewealth.error.exception.InvalidExchangeRateQueryException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

class ErrorHandlerTest {

  private static final String VEHICLE_ALREADY_EXISTS_DESCRIPTION = "Vehicle already exists";

  private final ErrorHandler errorHandler = new ErrorHandler();

  @Test
  void shouldReturnInternalServerErrorForGenericException() {
    ResponseEntity<ErrorResponse> response =
        errorHandler.handleGenericException(new RuntimeException("Unexpected"));

    assertErrorResponse(
        response,
        HttpStatus.INTERNAL_SERVER_ERROR,
        ErrorDefinition.GENERIC_INTERNAL_ERROR,
        ErrorDefinition.GENERIC_INTERNAL_ERROR.getDescription());
  }

  @Test
  void shouldReturnTypedBadRequestForInvalidExchangeRateQuery() {
    ErrorDefinition errorDefinition = ErrorDefinition.EXCHANGE_RATE_CURRENCY_PAIR_COUNT_MISMATCH;

    ResponseEntity<ErrorResponse> response =
        errorHandler.handleInvalidExchangeRateQuery(
            new InvalidExchangeRateQueryException(errorDefinition));

    assertErrorResponse(
        response, HttpStatus.BAD_REQUEST, errorDefinition, errorDefinition.getDescription());
  }

  @Test
  void shouldReturnInternalServerErrorForInconsistentExchangeRateData() {
    ErrorDefinition errorDefinition = ErrorDefinition.EXCHANGE_RATE_EFFECTIVE_DATES_MISMATCH;

    ResponseEntity<ErrorResponse> response =
        errorHandler.handleExchangeRateDataInconsistency(
            new ExchangeRateDataInconsistencyException(
                errorDefinition,
                USD_CURRENCY,
                GBP_CURRENCY,
                USD_CURRENCY,
                LocalDate.parse(EXCHANGE_RATE_TEST_DATE),
                GBP_CURRENCY,
                LocalDate.parse("2026-11-25")));

    assertErrorResponse(
        response,
        HttpStatus.INTERNAL_SERVER_ERROR,
        errorDefinition,
        errorDefinition
            .getDescription()
            .formatted(
                USD_CURRENCY,
                GBP_CURRENCY,
                USD_CURRENCY,
                LocalDate.parse(EXCHANGE_RATE_TEST_DATE),
                GBP_CURRENCY,
                LocalDate.parse("2026-11-25")));
  }

  @Test
  void shouldReturnBadRequestErrorWhenResponseStatusExceptionHasBadRequestStatus() {
    ResponseEntity<ErrorResponse> response =
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.BAD_REQUEST));

    assertErrorResponse(
        response,
        HttpStatus.BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST,
        ErrorDefinition.GENERIC_BAD_REQUEST.getDescription());
  }

  @Test
  void shouldReturnNotFoundErrorWhenResponseStatusExceptionHasNotFoundStatus() {
    ResponseEntity<ErrorResponse> response =
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.NOT_FOUND));

    assertErrorResponse(
        response,
        HttpStatus.NOT_FOUND,
        ErrorDefinition.GENERIC_NOT_FOUND,
        ErrorDefinition.GENERIC_NOT_FOUND.getDescription());
  }

  @Test
  void shouldUseReasonAsDescriptionWhenResponseStatusExceptionProvidesIt() {
    ResponseEntity<ErrorResponse> response =
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.CONFLICT, VEHICLE_ALREADY_EXISTS_DESCRIPTION));

    assertErrorResponse(
        response,
        HttpStatus.CONFLICT,
        ErrorDefinition.GENERIC_CONFLICT,
        VEHICLE_ALREADY_EXISTS_DESCRIPTION);
  }

  @Test
  void shouldReturnRateLimitBackendErrorForServiceUnavailable() {
    ResponseEntity<ErrorResponse> response =
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));

    assertErrorResponse(
        response,
        HttpStatus.SERVICE_UNAVAILABLE,
        ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE,
        ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription());
  }

  @Test
  void shouldReturnRateLimitExceededErrorForTooManyRequests() {
    ResponseEntity<ErrorResponse> response =
        errorHandler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS));

    assertErrorResponse(
        response,
        HttpStatus.TOO_MANY_REQUESTS,
        ErrorDefinition.RATE_LIMIT_EXCEEDED,
        ErrorDefinition.RATE_LIMIT_EXCEEDED.getDescription());
  }

  private void assertErrorResponse(
      ResponseEntity<ErrorResponse> response,
      HttpStatus expectedStatus,
      ErrorDefinition expectedErrorDefinition,
      String expectedDescription) {
    assertThat(response.getStatusCode()).isEqualTo(expectedStatus);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().getCode()).isEqualTo(expectedErrorDefinition.getCode());
    assertThat(response.getBody().getType()).isEqualTo(expectedErrorDefinition.getType());
    assertThat(response.getBody().getDescription()).isEqualTo(expectedDescription);
  }
}
