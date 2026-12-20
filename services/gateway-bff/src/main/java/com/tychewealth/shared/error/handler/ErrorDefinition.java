package com.tychewealth.shared.error.handler;

import org.springframework.http.HttpStatus;

/** Public error definitions for the Gateway BFF. */
public enum ErrorDefinition {
  UNAUTHORIZED("BFF-001", "UNAUTHORIZED", "Authentication is required", HttpStatus.UNAUTHORIZED),
  FORBIDDEN(
      "BFF-002", "FORBIDDEN", "You are not allowed to perform this request", HttpStatus.FORBIDDEN),
  SESSION_CAPACITY_REACHED(
      "BFF-003",
      "SERVICE_UNAVAILABLE",
      "The maximum number of browser sessions has been reached",
      HttpStatus.SERVICE_UNAVAILABLE),
  DOWNSTREAM_REQUEST_REJECTED(
      "BFF-004",
      "REQUEST_REJECTED",
      "We couldn't complete your request. Please check the information and try again.",
      HttpStatus.BAD_GATEWAY),
  DOWNSTREAM_FAILURE(
      "BFF-005",
      "SERVICE_ERROR",
      "Something went wrong. Please try again later.",
      HttpStatus.BAD_GATEWAY),
  DOWNSTREAM_UNAVAILABLE(
      "BFF-006",
      "SERVICE_UNAVAILABLE",
      "The service is temporarily unavailable. Please try again later.",
      HttpStatus.SERVICE_UNAVAILABLE),
  DOWNSTREAM_TIMEOUT(
      "BFF-007",
      "GATEWAY_TIMEOUT",
      "The request took too long. Please try again.",
      HttpStatus.GATEWAY_TIMEOUT);

  private final String code;
  private final String type;
  private final String description;
  private final HttpStatus status;

  ErrorDefinition(String code, String type, String description, HttpStatus status) {
    this.code = code;
    this.type = type;
    this.description = description;
    this.status = status;
  }

  public String code() {
    return code;
  }

  public String type() {
    return type;
  }

  public String description() {
    return description;
  }

  public HttpStatus status() {
    return status;
  }
}
