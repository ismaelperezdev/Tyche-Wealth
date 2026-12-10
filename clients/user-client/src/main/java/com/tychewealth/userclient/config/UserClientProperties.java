package com.tychewealth.userclient.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** Connection settings for the internal user service. */
@ConfigurationProperties("clients.user-service")
public record UserClientProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {

  private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(5);

  public UserClientProperties {
    if (!StringUtils.hasText(baseUrl)) {
      throw new IllegalArgumentException("clients.user-service.base-url must not be blank");
    }
    connectTimeout = connectTimeout == null ? DEFAULT_CONNECT_TIMEOUT : connectTimeout;
    readTimeout = readTimeout == null ? DEFAULT_READ_TIMEOUT : readTimeout;
    if (connectTimeout.isNegative() || connectTimeout.isZero()) {
      throw new IllegalArgumentException("clients.user-service.connect-timeout must be positive");
    }
    if (readTimeout.isNegative() || readTimeout.isZero()) {
      throw new IllegalArgumentException("clients.user-service.read-timeout must be positive");
    }
  }
}
