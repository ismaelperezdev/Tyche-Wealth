package com.tychewealth.ratelimit;

import static com.tychewealth.constants.TestConstants.TEST_RATE_LIMIT_STORE_UNAVAILABLE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tychewealth.testhelper.InMemoryRateLimitStore;
import com.tychewealth.testhelper.RateLimitWebTestHelper.MutableClock;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;

class RateLimitInterceptorTest {
  private static final String NAMESPACE = "test:auth";

  @Test
  void rejectsRequestsOverQuotaAndRecordsCallbacks() {
    AtomicInteger requests = new AtomicInteger();
    AtomicInteger rejected = new AtomicInteger();
    InMemoryRateLimitStore store = new InMemoryRateLimitStore(new MutableClock());
    RateLimitInterceptor interceptor =
        buildInterceptor(
            store,
            1,
            new RateLimitCallbacks(
                ignored -> requests.incrementAndGet(), ignored -> rejected.incrementAndGet(), null),
            true);
    MockHttpServletRequest request = request("198.51.100.10");
    MockHttpServletResponse response = new MockHttpServletResponse();

    interceptor.preHandle(request, response, handler());
    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () -> interceptor.preHandle(request, response, handler()));

    assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
    assertEquals(2, requests.get());
    assertEquals(1, rejected.get());
  }

  @Test
  void failClosedModeReturnsServiceUnavailableAndRecordsStoreFailure() {
    AtomicInteger failures = new AtomicInteger();
    RateLimitStore failingStore = failingStore();
    RateLimitInterceptor interceptor =
        buildInterceptor(
            failingStore,
            1,
            new RateLimitCallbacks(null, null, ignored -> failures.incrementAndGet()),
            true);

    ResponseStatusException exception =
        assertThrows(
            ResponseStatusException.class,
            () ->
                interceptor.preHandle(
                    request("198.51.100.10"), new MockHttpServletResponse(), handler()));

    assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
    assertEquals(1, failures.get());
  }

  @Test
  void failOpenModePropagatesStoreFailure() {
    RateLimitInterceptor interceptor =
        buildInterceptor(failingStore(), 1, RateLimitCallbacks.none(), false);

    IllegalStateException exception =
        assertThrows(
            IllegalStateException.class,
            () ->
                interceptor.preHandle(
                    request("198.51.100.10"), new MockHttpServletResponse(), handler()));

    assertEquals(TEST_RATE_LIMIT_STORE_UNAVAILABLE, exception.getMessage());
  }

  private RateLimitInterceptor buildInterceptor(
      RateLimitStore store, int maxRequests, RateLimitCallbacks callbacks, boolean failClosed) {
    return new RateLimitInterceptor(
        store,
        ignored -> new RateLimitRule(NAMESPACE, maxRequests, Duration.ofSeconds(60)),
        HttpServletRequest::getRemoteAddr,
        new RateLimitErrorHandler() {
          @Override
          public RuntimeException rateLimited(HttpServletRequest request) {
            return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
          }

          @Override
          public RuntimeException storeUnavailable(
              HttpServletRequest request,
              String namespace,
              String clientKey,
              RuntimeException cause) {
            return failClosed ? new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE) : cause;
          }
        },
        callbacks);
  }

  private RateLimitStore failingStore() {
    RateLimitStore store = mock(RateLimitStore.class);
    when(store.increment(anyString(), anyString(), any(Duration.class)))
        .thenThrow(new IllegalStateException(TEST_RATE_LIMIT_STORE_UNAVAILABLE));
    return store;
  }

  private MockHttpServletRequest request(String remoteAddress) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRemoteAddr(remoteAddress);
    return request;
  }

  private HandlerMethod handler() {
    try {
      return new HandlerMethod(new TestController(), "limited");
    } catch (NoSuchMethodException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private static class TestController {
    @RateLimited("TEST")
    public void limited() {}
  }
}
