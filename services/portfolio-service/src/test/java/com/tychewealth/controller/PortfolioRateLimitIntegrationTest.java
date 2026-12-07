package com.tychewealth.controller;

import static com.tychewealth.constants.TestConstants.TEST_USER_ID;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tychewealth.config.RateLimitConfig;
import com.tychewealth.dto.ratelimit.RateLimitPropertiesDto;
import com.tychewealth.ratelimit.RateLimitKey;
import com.tychewealth.ratelimit.RateLimitStore;
import com.tychewealth.testhelper.InMemoryRateLimitStoreTest;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.handler.MappedInterceptor;

class PortfolioRateLimitIntegrationTest {

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  @ParameterizedTest
  @MethodSource("com.tychewealth.testdata.EndpointTestData#rateLimitedEndpoints")
  void endpointReturnsTooManyRequestsWhenRateLimitIsExceeded(
      RateLimitKey rateLimitKey, MockHttpServletRequest request, HandlerMethod handlerMethod) {
    RateLimitPropertiesDto properties = new RateLimitPropertiesDto();
    properties.getRules().put(rateLimitKey, new RateLimitPropertiesDto.RateLimitDto(1, 60));
    RateLimitStore rateLimitStore = new InMemoryRateLimitStoreTest(Clock.systemUTC());
    RateLimitConfig rateLimitConfig = new RateLimitConfig(properties, rateLimitStore);
    CapturingInterceptorRegistry registry = new CapturingInterceptorRegistry();
    rateLimitConfig.addInterceptors(registry);

    HandlerInterceptor interceptor =
        ((MappedInterceptor) registry.registeredInterceptors().getFirst()).getInterceptor();
    SecurityContextHolder.getContext()
        .setAuthentication(new UsernamePasswordAuthenticationToken(TEST_USER_ID, null, List.of()));
    MockHttpServletResponse response = new MockHttpServletResponse();

    assertDoesNotThrow(() -> interceptor.preHandle(request, response, handlerMethod));

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> interceptor.preHandle(request, response, handlerMethod));
    assertEquals(429, exception.getStatusCode().value());
  }

  private static class CapturingInterceptorRegistry extends InterceptorRegistry {

    List<Object> registeredInterceptors() {
      return super.getInterceptors();
    }
  }
}
