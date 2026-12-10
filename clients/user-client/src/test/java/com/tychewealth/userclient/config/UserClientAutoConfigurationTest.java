package com.tychewealth.userclient.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.tychewealth.userclient.UserClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClient;

class UserClientAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(UserClientAutoConfiguration.class))
          .withBean(RestClient.Builder.class, RestClient::builder);

  @Test
  void doesNotCreateClientWhenBaseUrlIsNotConfigured() {
    contextRunner.run(context -> assertThat(context).doesNotHaveBean(UserClient.class));
  }

  @Test
  void createsClientWithDefaultTimeoutsWhenBaseUrlIsConfigured() {
    contextRunner
        .withPropertyValues("clients.user-service.base-url=http://localhost:8080")
        .run(
            context -> {
              assertThat(context).hasSingleBean(UserClient.class);
              UserClientProperties properties = context.getBean(UserClientProperties.class);
              assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
              assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(5));
            });
  }

  @Test
  void bindsConfiguredTimeouts() {
    contextRunner
        .withPropertyValues(
            "clients.user-service.base-url=http://localhost:8080",
            "clients.user-service.connect-timeout=3s",
            "clients.user-service.read-timeout=7s")
        .run(
            context -> {
              UserClientProperties properties = context.getBean(UserClientProperties.class);
              assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(3));
              assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(7));
            });
  }

  @Test
  void usesApplicationProvidedClientWhenPresent() {
    UserClient customClient = new UserClient(RestClient.builder().build());

    contextRunner
        .withPropertyValues("clients.user-service.base-url=http://localhost:8080")
        .withBean(UserClient.class, () -> customClient)
        .run(context -> assertThat(context.getBean(UserClient.class)).isSameAs(customClient));
  }
}
