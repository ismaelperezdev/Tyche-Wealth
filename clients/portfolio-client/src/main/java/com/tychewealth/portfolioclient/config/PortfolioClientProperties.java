package com.tychewealth.portfolioclient.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/** Connection settings for the internal portfolio service. */
@ConfigurationProperties("clients.portfolio-service")
public record PortfolioClientProperties(
    String baseUrl, Duration connectTimeout, Duration readTimeout) {

  private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(2);
  private static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(100);

  public PortfolioClientProperties {
    if (!StringUtils.hasText(baseUrl)) {
      throw new IllegalArgumentException("clients.portfolio-service.base-url must not be blank");
    }
    connectTimeout = connectTimeout == null ? DEFAULT_CONNECT_TIMEOUT : connectTimeout;
    readTimeout = readTimeout == null ? DEFAULT_READ_TIMEOUT : readTimeout;
    if (connectTimeout.isNegative() || connectTimeout.isZero()) {
      throw new IllegalArgumentException(
          "clients.portfolio-service.connect-timeout must be positive");
    }
    if (readTimeout.isNegative() || readTimeout.isZero()) {
      throw new IllegalArgumentException("clients.portfolio-service.read-timeout must be positive");
    }
  }
}
