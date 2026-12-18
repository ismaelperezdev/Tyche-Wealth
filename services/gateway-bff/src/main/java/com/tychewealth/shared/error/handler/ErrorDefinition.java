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
      HttpStatus.SERVICE_UNAVAILABLE);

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
