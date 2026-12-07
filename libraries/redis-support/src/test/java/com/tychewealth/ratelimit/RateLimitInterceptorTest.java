package com.tychewealth.ratelimit;

import static com.tychewealth.testdata.RateLimitTestData.CLIENT_KEY;
import static com.tychewealth.testdata.RateLimitTestData.METHOD_RULE_KEY;
import static com.tychewealth.testdata.RateLimitTestData.NAMESPACE;
import static com.tychewealth.testdata.RateLimitTestData.WINDOW;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

@RateLimited("CLASS_RULE")
class RateLimitInterceptorTest {

  @Test
  void ignoresHandlersWithoutRateLimitAnnotation() throws Exception {
    RateLimitStore store = mock(RateLimitStore.class);
    RateLimitInterceptor interceptor = interceptor(store, 1, RateLimitCallbacks.none());

    boolean continueChain =
        interceptor.preHandle(
            request(), new MockHttpServletResponse(), new HandlerMethod(new Object(), "toString"));

    assertTrue(continueChain);
    verify(store, never()).increment(any(), any(), any());
  }

  @Test
  void allowsAnnotatedRequestWithinQuotaAndRecordsRequestCallback() throws Exception {
    RateLimitStore store = mock(RateLimitStore.class);
    when(store.increment(NAMESPACE, CLIENT_KEY, WINDOW)).thenReturn(1L);
    List<String> recordedKeys = new ArrayList<>();
    RateLimitInterceptor interceptor =
        interceptor(store, 1, new RateLimitCallbacks(recordedKeys::add, null, null));

    boolean continueChain =
        interceptor.preHandle(
            request(), new MockHttpServletResponse(), new HandlerMethod(this, "methodLimited"));

    assertTrue(continueChain);
    assertTrue(recordedKeys.contains(METHOD_RULE_KEY));
    verify(store).increment(NAMESPACE, CLIENT_KEY, WINDOW);
  }

  @Test
  void rejectsRequestOverQuotaAndRecordsRejectionCallback() throws Exception {
    RateLimitStore store = mock(RateLimitStore.class);
    when(store.increment(NAMESPACE, CLIENT_KEY, WINDOW)).thenReturn(2L);
    RuntimeException rejection = new RuntimeException("too many requests");
    RateLimitErrorHandler errorHandler = mock(RateLimitErrorHandler.class);
    when(errorHandler.rateLimited(any())).thenReturn(rejection);
    List<String> rejectedKeys = new ArrayList<>();
    RateLimitInterceptor interceptor =
        interceptor(store, 1, new RateLimitCallbacks(null, rejectedKeys::add, null), errorHandler);

    RuntimeException thrown =
        assertThrows(
            RuntimeException.class,
            () ->
                interceptor.preHandle(
                    request(),
                    new MockHttpServletResponse(),
                    new HandlerMethod(this, "methodLimited")));

    assertSame(rejection, thrown);
    assertTrue(rejectedKeys.contains(METHOD_RULE_KEY));
    verify(errorHandler).rateLimited(any());
  }

  @Test
  void delegatesStoreFailureAndRecordsFailureCallback() throws Exception {
    RateLimitStore store = mock(RateLimitStore.class);
    RuntimeException storeFailure = new IllegalStateException("store unavailable");
    when(store.increment(NAMESPACE, CLIENT_KEY, WINDOW)).thenThrow(storeFailure);
    RuntimeException mappedFailure = new RuntimeException("mapped store failure");
    RateLimitErrorHandler errorHandler = mock(RateLimitErrorHandler.class);
    when(errorHandler.storeUnavailable(any(), eq(NAMESPACE), eq(CLIENT_KEY), eq(storeFailure)))
        .thenReturn(mappedFailure);
    List<String> failedKeys = new ArrayList<>();
    RateLimitInterceptor interceptor =
        interceptor(store, 1, new RateLimitCallbacks(null, null, failedKeys::add), errorHandler);

    RuntimeException thrown =
        assertThrows(
            RuntimeException.class,
            () ->
                interceptor.preHandle(
                    request(),
                    new MockHttpServletResponse(),
                    new HandlerMethod(this, "methodLimited")));

    assertSame(mappedFailure, thrown);
    assertTrue(failedKeys.contains(METHOD_RULE_KEY));
    verify(errorHandler).storeUnavailable(any(), eq(NAMESPACE), eq(CLIENT_KEY), eq(storeFailure));
  }

  @Test
  void usesClassLevelAnnotationWhenMethodIsNotAnnotated() throws Exception {
    RateLimitStore store = mock(RateLimitStore.class);
    when(store.increment(NAMESPACE, CLIENT_KEY, WINDOW)).thenReturn(1L);
    List<String> recordedKeys = new ArrayList<>();
    RateLimitInterceptor interceptor =
        interceptor(store, 1, new RateLimitCallbacks(recordedKeys::add, null, null));

    boolean continueChain =
        interceptor.preHandle(
            request(), new MockHttpServletResponse(), new HandlerMethod(this, "classLimited"));

    assertTrue(continueChain);
    assertTrue(recordedKeys.contains("CLASS_RULE"));
    verify(store).increment(NAMESPACE, CLIENT_KEY, WINDOW);
  }

  @RateLimited(METHOD_RULE_KEY)
  public void methodLimited() {}

  public void classLimited() {}

  private RateLimitInterceptor interceptor(
      RateLimitStore store, long maxRequests, RateLimitCallbacks callbacks) {
    return interceptor(store, maxRequests, callbacks, mock(RateLimitErrorHandler.class));
  }

  private RateLimitInterceptor interceptor(
      RateLimitStore store,
      long maxRequests,
      RateLimitCallbacks callbacks,
      RateLimitErrorHandler errorHandler) {
    return new RateLimitInterceptor(
        store,
        key -> new RateLimitRule(NAMESPACE, maxRequests, WINDOW),
        ignored -> CLIENT_KEY,
        errorHandler,
        callbacks);
  }

  private static MockHttpServletRequest request() {
    return new MockHttpServletRequest();
  }
}
