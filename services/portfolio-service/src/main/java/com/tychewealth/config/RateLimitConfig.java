package com.tychewealth.config;

import static com.tychewealth.constants.LogConstants.AUTH;
import static com.tychewealth.constants.LogConstants.RATE_LIMIT_ACTION;
import static com.tychewealth.constants.LogConstants.RATE_LIMIT_STORE_UNAVAILABLE_CONTEXT;
import static com.tychewealth.constants.LogConstants.RATE_LIMIT_STORE_UNAVAILABLE_MESSAGE;
import static com.tychewealth.constants.LogConstants.REQUEST_CONFLICT;

import com.tychewealth.dto.ratelimit.RateLimitPropertiesDto;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.ratelimit.RateLimitErrorHandler;
import com.tychewealth.ratelimit.RateLimitInterceptor;
import com.tychewealth.ratelimit.RateLimitKey;
import com.tychewealth.ratelimit.RateLimitRule;
import com.tychewealth.ratelimit.RateLimitStore;
import com.tychewealth.utils.Utils;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the application-wide rate-limit interceptor.
 *
 * <p>Initializes rate-limit properties and storage, applies the interceptor to all MVC paths, and
 * exposes a reset operation for all configured rate-limit namespaces.
 */
@Configuration
@EnableConfigurationProperties(RateLimitPropertiesDto.class)
public class RateLimitConfig implements WebMvcConfigurer {

  private static final Logger log = LoggerFactory.getLogger(RateLimitConfig.class);

  private final RateLimitInterceptor rateLimitInterceptor;
  private final RateLimitStore rateLimitStore;

  public RateLimitConfig(RateLimitPropertiesDto properties, RateLimitStore rateLimitStore) {
    this.rateLimitInterceptor =
        new RateLimitInterceptor(
            rateLimitStore,
            key -> {
              RateLimitKey rateLimitKey = RateLimitKey.valueOf(key);
              RateLimitPropertiesDto.RateLimitDto configured = properties.ruleFor(rateLimitKey);
              return new RateLimitRule(
                  rateLimitKey.namespace(),
                  configured.getMaxRequests(),
                  Duration.ofSeconds(configured.getWindowSeconds()));
            },
            RateLimitConfig::resolveClientKey,
            new RateLimitErrorHandler() {
              @Override
              public RuntimeException rateLimited(HttpServletRequest request) {
                return Utils.rateLimited(null);
              }

              @Override
              public RuntimeException storeUnavailable(
                  HttpServletRequest request,
                  String namespace,
                  String clientKey,
                  RuntimeException cause) {
                log.error(
                    REQUEST_CONFLICT + RATE_LIMIT_STORE_UNAVAILABLE_CONTEXT,
                    AUTH,
                    RATE_LIMIT_ACTION,
                    RATE_LIMIT_STORE_UNAVAILABLE_MESSAGE,
                    request.getRequestURI(),
                    namespace,
                    clientKey,
                    cause);
                return new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    ErrorDefinition.RATE_LIMIT_BACKEND_UNAVAILABLE.getDescription());
              }
            });
    this.rateLimitStore = rateLimitStore;
  }

  private static String resolveClientKey(HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null
        && authentication.isAuthenticated()
        && authentication.getPrincipal() instanceof Long userId) {
      return "user:" + userId;
    }

    String remoteAddress = request.getRemoteAddr();
    return remoteAddress == null || remoteAddress.isBlank() ? "anonymous" : "ip:" + remoteAddress;
  }

  @Override
  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(rateLimitInterceptor).addPathPatterns("/**");
  }

  public void resetAll() {
    for (RateLimitKey key : RateLimitKey.values()) {
      rateLimitStore.resetNamespace(key.namespace());
    }
  }
}
