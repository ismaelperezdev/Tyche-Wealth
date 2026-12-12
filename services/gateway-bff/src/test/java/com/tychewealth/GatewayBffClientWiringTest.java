package com.tychewealth;

import static org.assertj.core.api.Assertions.assertThat;

import com.tychewealth.portfolioclient.PortfolioClient;
import com.tychewealth.portfolioclient.config.PortfolioClientAutoConfiguration;
import com.tychewealth.portfolioclient.config.PortfolioClientProperties;
import com.tychewealth.userclient.UserClient;
import com.tychewealth.userclient.config.UserClientAutoConfiguration;
import com.tychewealth.userclient.config.UserClientProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClient;

class GatewayBffClientWiringTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  UserClientAutoConfiguration.class, PortfolioClientAutoConfiguration.class))
          .withBean(RestClient.Builder.class, RestClient::builder)
          .withPropertyValues(
              "clients.user-service.base-url=http://localhost:8080",
              "clients.portfolio-service.base-url=http://localhost:8082");

  @Test
  void autoConfiguresBothDownstreamClientsWithTheirDefaultTimeouts() {
    contextRunner.run(
        context -> {
          assertThat(context).hasSingleBean(UserClient.class);
          UserClientProperties userProperties = context.getBean(UserClientProperties.class);
          assertThat(userProperties.baseUrl()).isEqualTo("http://localhost:8080");
          assertThat(userProperties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
          assertThat(userProperties.readTimeout()).isEqualTo(Duration.ofSeconds(5));

          assertThat(context).hasSingleBean(PortfolioClient.class);
          PortfolioClientProperties portfolioProperties =
              context.getBean(PortfolioClientProperties.class);
          assertThat(portfolioProperties.baseUrl()).isEqualTo("http://localhost:8082");
          assertThat(portfolioProperties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
          assertThat(portfolioProperties.readTimeout()).isEqualTo(Duration.ofSeconds(100));
        });
  }
}
