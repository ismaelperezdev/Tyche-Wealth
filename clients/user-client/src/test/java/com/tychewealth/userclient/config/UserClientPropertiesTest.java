package com.tychewealth.userclient.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class UserClientPropertiesTest {

  @Test
  void appliesDefaultTimeoutsWhenTheyAreNotConfigured() {
    UserClientProperties properties = new UserClientProperties("http://localhost:8080", null, null);

    assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
    assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(5));
  }

  @Test
  void rejectsBlankBaseUrl() {
    assertThatThrownBy(() -> new UserClientProperties(" ", null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("clients.user-service.base-url must not be blank");
  }

  @Test
  void rejectsNonPositiveTimeouts() {
    assertThatThrownBy(
            () ->
                new UserClientProperties(
                    "http://localhost:8080", Duration.ZERO, Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("clients.user-service.connect-timeout must be positive");

    assertThatThrownBy(
            () ->
                new UserClientProperties(
                    "http://localhost:8080", Duration.ofSeconds(1), Duration.ofSeconds(-1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("clients.user-service.read-timeout must be positive");
  }
}
