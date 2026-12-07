package com.tychewealth.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.NonNull;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/** Enforces the rule declared by {@link RateLimited} using the shared rate-limit store. */
public class RateLimitInterceptor implements HandlerInterceptor {
  private final RateLimitStore rateLimitStore;
  private final Function<String, RateLimitRule> ruleResolver;
  private final Function<HttpServletRequest, String> clientKeyResolver;
  private final RateLimitErrorHandler errorHandler;
  private final RateLimitCallbacks callbacks;

  public RateLimitInterceptor(
      RateLimitStore rateLimitStore,
      Function<String, RateLimitRule> ruleResolver,
      Function<HttpServletRequest, String> clientKeyResolver,
      RateLimitErrorHandler errorHandler) {
    this(rateLimitStore, ruleResolver, clientKeyResolver, errorHandler, RateLimitCallbacks.none());
  }

  public RateLimitInterceptor(
      RateLimitStore rateLimitStore,
      Function<String, RateLimitRule> ruleResolver,
      Function<HttpServletRequest, String> clientKeyResolver,
      RateLimitErrorHandler errorHandler,
      RateLimitCallbacks callbacks) {
    this.rateLimitStore = Objects.requireNonNull(rateLimitStore, "rateLimitStore must not be null");
    this.ruleResolver = Objects.requireNonNull(ruleResolver, "ruleResolver must not be null");
    this.clientKeyResolver =
        Objects.requireNonNull(clientKeyResolver, "clientKeyResolver must not be null");
    this.errorHandler = Objects.requireNonNull(errorHandler, "errorHandler must not be null");
    this.callbacks = Objects.requireNonNullElseGet(callbacks, RateLimitCallbacks::none);
  }

  @Override
  public boolean preHandle(
      @NonNull HttpServletRequest request,
      @NonNull HttpServletResponse response,
      @NonNull Object handler) {
    if (!(handler instanceof HandlerMethod handlerMethod)) {
      return true;
    }

    RateLimited annotation = findRateLimited(handlerMethod);
    if (annotation == null) {
      return true;
    }

    callbacks.requestRecorder().accept(annotation.value());
    RateLimitRule rule = ruleResolver.apply(annotation.value());
    String clientKey = clientKeyResolver.apply(request);
    long requestCount;
    try {
      requestCount = rateLimitStore.increment(rule.namespace(), clientKey, rule.window());
    } catch (RuntimeException ex) {
      callbacks.storeFailureRecorder().accept(annotation.value());
      throw errorHandler.storeUnavailable(request, rule.namespace(), clientKey, ex);
    }

    if (requestCount > rule.maxRequests()) {
      callbacks.rejectionRecorder().accept(annotation.value());
      throw errorHandler.rateLimited(request);
    }
    return true;
  }

  private RateLimited findRateLimited(HandlerMethod handlerMethod) {
    RateLimited rateLimited =
        AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), RateLimited.class);
    if (rateLimited != null) {
      return rateLimited;
    }
    return AnnotatedElementUtils.findMergedAnnotation(
        handlerMethod.getBeanType(), RateLimited.class);
  }
}
