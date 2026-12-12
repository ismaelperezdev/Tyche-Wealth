package com.tychewealth.shared.config;

import com.tychewealth.userclient.config.UserClientRestClientCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Provides a socket-free RestClient transport for BFF integration tests. */
@TestConfiguration(proxyBeanMethods = false)
class GatewayBffMockRestClientConfiguration {

  @Bean
  MockRestClientFixture mockRestClientFixture() {
    return new MockRestClientFixture();
  }

  @Bean
  RestClient.Builder restClientBuilder() {
    return RestClient.builder();
  }

  @Bean
  @Order(Ordered.LOWEST_PRECEDENCE)
  UserClientRestClientCustomizer mockRestServiceServerCustomizer(
      MockRestClientFixture mockRestClientFixture) {
    return mockRestClientFixture::bindTo;
  }

  static class MockRestClientFixture {
    private MockRestServiceServer mockServer;

    void bindTo(RestClient.Builder builder) {
      mockServer = MockRestServiceServer.bindTo(builder).build();
    }

    MockRestServiceServer mockServer() {
      return mockServer;
    }
  }
}
