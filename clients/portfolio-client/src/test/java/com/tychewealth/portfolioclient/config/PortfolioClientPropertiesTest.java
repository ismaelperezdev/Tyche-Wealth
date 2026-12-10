package com.tychewealth.portfolioclient.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class PortfolioClientPropertiesTest {

  @Test
  void appliesDefaultTimeoutsWhenTheyAreNotConfigured() {
    PortfolioClientProperties properties =
        new PortfolioClientProperties("http://localhost:8082", null, null);

    assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
    assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(100));
  }

  @Test
  void rejectsBlankBaseUrl() {
    assertThatThrownBy(() -> new PortfolioClientProperties(" ", null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("clients.portfolio-service.base-url must not be blank");
  }

  @Test
  void rejectsNonPositiveTimeouts() {
    assertThatThrownBy(
            () ->
                new PortfolioClientProperties(
                    "http://localhost:8082", Duration.ZERO, Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("clients.portfolio-service.connect-timeout must be positive");

    assertThatThrownBy(
            () ->
                new PortfolioClientProperties(
                    "http://localhost:8082", Duration.ofSeconds(1), Duration.ofSeconds(-1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("clients.portfolio-service.read-timeout must be positive");
  }
}
