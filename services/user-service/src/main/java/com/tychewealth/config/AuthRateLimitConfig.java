package com.tychewealth.config;

import com.tychewealth.dto.ratelimit.AuthRateLimitPropertiesDto;
import com.tychewealth.enums.AuthMetricEnum;
import com.tychewealth.error.handler.ErrorHandler;
import com.tychewealth.monitoring.AuthMetrics;
import com.tychewealth.ratelimit.RateLimitCallbacks;
import com.tychewealth.ratelimit.RateLimitInterceptor;
import com.tychewealth.ratelimit.RateLimitStore;
import com.tychewealth.ratelimit.support.AuthRateLimitKey;
import com.tychewealth.security.support.TrustedClientIpResolver;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Registers the shared rate-limit interceptor for the application. */
@Configuration
@EnableConfigurationProperties(AuthRateLimitPropertiesDto.class)
public class AuthRateLimitConfig implements WebMvcConfigurer {
  private final RateLimitInterceptor rateLimitInterceptor;
  private final RateLimitStore rateLimitStore;

  public AuthRateLimitConfig(
      AuthRateLimitPropertiesDto properties,
      AuthMetrics authMetrics,
      RateLimitStore rateLimitStore,
      ErrorHandler errorHandler,
      @Value("${app.security.bff-ip-forwarding.shared-secret:}") String bffSharedSecret) {
    this.rateLimitStore = rateLimitStore;
    TrustedClientIpResolver clientIpResolver = new TrustedClientIpResolver(bffSharedSecret);
    this.rateLimitInterceptor =
        new RateLimitInterceptor(
            rateLimitStore,
            key -> properties.ruleFor(AuthRateLimitKey.valueOf(key)),
            clientIpResolver::resolve,
            errorHandler,
            new RateLimitCallbacks(
                key -> recordMetric(AuthRateLimitKey.valueOf(key).requestMetric(), authMetrics),
                key -> recordMetric(AuthRateLimitKey.valueOf(key).rejectionMetric(), authMetrics),
                key ->
                    recordMetric(AuthRateLimitKey.valueOf(key).storeFailureMetric(), authMetrics)));
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/**");
  }

  public void resetAll() {
    Arrays.stream(AuthRateLimitKey.values())
        .map(AuthRateLimitKey::namespace)
        .forEach(rateLimitStore::resetNamespace);
  }

  private static void recordMetric(AuthMetricEnum metric, AuthMetrics authMetrics) {
    if (metric != null) {
      authMetrics.incrementMetric(metric);
    }
  }
}
