package com.tychewealth.security.support;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class TrustedClientIpResolverTest {
  private static final String SHARED_SECRET = "test-bff-secret";
  private static final String REMOTE_ADDRESS = "192.0.2.10";

  private final TrustedClientIpResolver resolver = new TrustedClientIpResolver(SHARED_SECRET);

  @Test
  void ignoresForwardedIpWithoutInternalSecret() {
    MockHttpServletRequest request = request();
    request.addHeader(TrustedClientIpResolver.CLIENT_IP_HEADER, "198.51.100.20");

    assertEquals(REMOTE_ADDRESS, resolver.resolve(request));
  }

  @Test
  void ignoresForwardedIpWithIncorrectInternalSecret() {
    MockHttpServletRequest request = request();
    request.addHeader(TrustedClientIpResolver.CLIENT_IP_HEADER, "198.51.100.20");
    request.addHeader(TrustedClientIpResolver.INTERNAL_SECRET_HEADER, "wrong-secret");

    assertEquals(REMOTE_ADDRESS, resolver.resolve(request));
  }

  @Test
  void usesForwardedIpWithCorrectInternalSecret() {
    MockHttpServletRequest request = request();
    request.addHeader(TrustedClientIpResolver.CLIENT_IP_HEADER, "198.51.100.20");
    request.addHeader(TrustedClientIpResolver.INTERNAL_SECRET_HEADER, SHARED_SECRET);

    assertEquals("198.51.100.20", resolver.resolve(request));
  }

  @Test
  void ignoresInvalidForwardedIpEvenWithCorrectInternalSecret() {
    MockHttpServletRequest request = request();
    request.addHeader(TrustedClientIpResolver.CLIENT_IP_HEADER, "attacker.example");
    request.addHeader(TrustedClientIpResolver.INTERNAL_SECRET_HEADER, SHARED_SECRET);

    assertEquals(REMOTE_ADDRESS, resolver.resolve(request));
  }

  @Test
  void doesNotTrustForwardedIpWhenNoSharedSecretIsConfigured() {
    TrustedClientIpResolver unconfiguredResolver = new TrustedClientIpResolver("");
    MockHttpServletRequest request = request();
    request.addHeader(TrustedClientIpResolver.CLIENT_IP_HEADER, "198.51.100.20");
    request.addHeader(TrustedClientIpResolver.INTERNAL_SECRET_HEADER, SHARED_SECRET);

    assertEquals(REMOTE_ADDRESS, unconfiguredResolver.resolve(request));
  }

  private MockHttpServletRequest request() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr(REMOTE_ADDRESS);
    return request;
  }
}
