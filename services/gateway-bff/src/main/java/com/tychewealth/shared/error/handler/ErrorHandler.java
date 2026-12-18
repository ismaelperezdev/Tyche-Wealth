package com.tychewealth.shared.error.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Writes the BFF's stable JSON error response for security failures. */
public class ErrorHandler {
  private final ObjectMapper objectMapper;

  public ErrorHandler(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public void handle(HttpServletResponse response, ErrorDefinition definition) throws IOException {
    response.setStatus(definition.status().value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
    objectMapper.writeValue(response.getOutputStream(), ErrorResponse.from(definition));
  }
}
