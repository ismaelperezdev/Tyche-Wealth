package com.tychewealth.config;

import com.tychewealth.ratelimit.MarketDataRateLimitKey;
import com.tychewealth.ratelimit.RateLimitErrorHandler;
import com.tychewealth.ratelimit.RateLimitInterceptor;
import com.tychewealth.ratelimit.RateLimitRule;
import com.tychewealth.ratelimit.RateLimitStore;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registers operation-specific rate limits for internal market-data reads. */
@Configuration
public class MarketDataRateLimitConfig implements WebMvcConfigurer {

  private final RateLimitInterceptor rateLimitInterceptor;

  public MarketDataRateLimitConfig(
      RateLimitStore rateLimitStore,
      @Value("${app.rate-limit.latest-max-requests:6000}") int latestMaxRequests,
      @Value("${app.rate-limit.checkpoints-max-requests:3000}") int checkpointsMaxRequests,
      @Value("${app.rate-limit.sampled-history-max-requests:3000}") int sampledHistoryMaxRequests,
      @Value("${app.rate-limit.exchange-rates-max-requests:3000}") int exchangeRatesMaxRequests) {
    Map<MarketDataRateLimitKey, Integer> maxRequests = new EnumMap<>(MarketDataRateLimitKey.class);
    maxRequests.put(MarketDataRateLimitKey.LATEST, latestMaxRequests);
    maxRequests.put(MarketDataRateLimitKey.CHECKPOINTS, checkpointsMaxRequests);
    maxRequests.put(MarketDataRateLimitKey.SAMPLED_HISTORY, sampledHistoryMaxRequests);
    maxRequests.put(MarketDataRateLimitKey.EXCHANGE_RATES, exchangeRatesMaxRequests);
    this.rateLimitInterceptor =
        new RateLimitInterceptor(
            rateLimitStore,
            key -> {
              MarketDataRateLimitKey rateLimitKey = MarketDataRateLimitKey.valueOf(key);
              return new RateLimitRule(
                  rateLimitKey.namespace(), maxRequests.get(rateLimitKey), Duration.ofMinutes(1));
            },
            MarketDataRateLimitConfig::resolveClientKey,
            new RateLimitErrorHandler() {
              @Override
              public RuntimeException rateLimited(HttpServletRequest request) {
                return new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS, "Rate limit exceeded");
              }

              @Override
              public RuntimeException storeUnavailable(
                  HttpServletRequest request,
                  String namespace,
                  String clientKey,
                  RuntimeException cause) {
                return new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Rate limit storage is unavailable", cause);
              }
            });
  }

  private static String resolveClientKey(HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null
        && authentication.isAuthenticated()
        && authentication.getPrincipal() instanceof Jwt jwt
        && jwt.getSubject() != null
        && !jwt.getSubject().isBlank()) {
      return "service:" + jwt.getSubject();
    }
    return "service:unknown";
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/internal/**");
  }
}
