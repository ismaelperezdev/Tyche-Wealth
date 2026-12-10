package com.tychewealth.portfolioclient.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.tychewealth.portfolioclient.PortfolioClient;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClient;

class PortfolioClientAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(PortfolioClientAutoConfiguration.class))
          .withBean(RestClient.Builder.class, RestClient::builder);

  @Test
  void doesNotCreateClientWhenBaseUrlIsNotConfigured() {
    contextRunner.run(context -> assertThat(context).doesNotHaveBean(PortfolioClient.class));
  }

  @Test
  void createsClientWithDefaultTimeoutsWhenBaseUrlIsConfigured() {
    contextRunner
        .withPropertyValues("clients.portfolio-service.base-url=http://localhost:8082")
        .run(
            context -> {
              assertThat(context).hasSingleBean(PortfolioClient.class);
              PortfolioClientProperties properties =
                  context.getBean(PortfolioClientProperties.class);
              assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
              assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(100));
            });
  }

  @Test
  void bindsConfiguredTimeouts() {
    contextRunner
        .withPropertyValues(
            "clients.portfolio-service.base-url=http://localhost:8082",
            "clients.portfolio-service.connect-timeout=3s",
            "clients.portfolio-service.read-timeout=90s")
        .run(
            context -> {
              PortfolioClientProperties properties =
                  context.getBean(PortfolioClientProperties.class);
              assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(3));
              assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(90));
            });
  }

  @Test
  void usesApplicationProvidedClientWhenPresent() {
    PortfolioClient customClient = new PortfolioClient(RestClient.builder().build());

    contextRunner
        .withPropertyValues("clients.portfolio-service.base-url=http://localhost:8082")
        .withBean(PortfolioClient.class, () -> customClient)
        .run(context -> assertThat(context.getBean(PortfolioClient.class)).isSameAs(customClient));
  }
}
