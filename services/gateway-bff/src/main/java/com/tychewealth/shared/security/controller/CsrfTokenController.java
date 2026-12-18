package com.tychewealth.shared.security.controller;

import com.tychewealth.shared.security.dto.CsrfTokenResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Provides the CSRF token required for browser requests that mutate state. */
@RestController
public class CsrfTokenController {
  public static final String PATH = "/api/csrf";

  @GetMapping(PATH)
  public ResponseEntity<CsrfTokenResponse> csrfToken(CsrfToken csrfToken) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(new CsrfTokenResponse(csrfToken.getToken(), csrfToken.getHeaderName()));
  }
}
