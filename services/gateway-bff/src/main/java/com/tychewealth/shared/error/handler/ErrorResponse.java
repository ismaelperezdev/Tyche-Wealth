package com.tychewealth.shared.error.handler;

/** Stable JSON error contract exposed by the Gateway BFF. */
public record ErrorResponse(String code, String type, String description) {

  public static ErrorResponse from(ErrorDefinition definition) {
    return new ErrorResponse(definition.code(), definition.type(), definition.description());
  }
}
