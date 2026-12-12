package com.tychewealth.userclient.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.sun.net.httpserver.HttpServer;
import com.tychewealth.userclient.UserClient;
import com.tychewealth.userclient.dto.auth.request.ForgotPasswordRequestDto;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.web.client.MockRestServiceServer;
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
              assertThat(context).doesNotHaveBean(UserClientRestClientCustomizer.class);
              UserClientProperties properties = context.getBean(UserClientProperties.class);
              assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
              assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(5));
            });
  }

  @Test
  void doesNotAddInternalHeadersWithoutCustomizer() throws IOException {
    AtomicReference<String> forwardedClientIp = new AtomicReference<>();
    AtomicReference<String> internalSecret = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
    server.createContext(
        "/tyche-wealth/user-service/v1/auth/forgot-password",
        exchange -> {
          forwardedClientIp.set(exchange.getRequestHeaders().getFirst("X-Tyche-Client-IP"));
          internalSecret.set(exchange.getRequestHeaders().getFirst("X-Tyche-Internal-Secret"));
          exchange.getRequestBody().readAllBytes();
          exchange.sendResponseHeaders(204, -1);
          exchange.close();
        });
    server.start();

    try {
      contextRunner
          .withPropertyValues(
              "clients.user-service.base-url=http://localhost:" + server.getAddress().getPort())
          .run(
              context -> {
                assertThat(context).doesNotHaveBean(UserClientRestClientCustomizer.class);
                context
                    .getBean(UserClient.class)
                    .forgotPassword(new ForgotPasswordRequestDto("investor@example.com"));
              });

      assertThat(forwardedClientIp).hasValue(null);
      assertThat(internalSecret).hasValue(null);
    } finally {
      server.stop(0);
    }
  }

  @Test
  void appliesOptionalRestClientCustomizerToOutboundRequests() {
    AtomicReference<MockRestServiceServer> serverReference = new AtomicReference<>();

    contextRunner
        .withPropertyValues("clients.user-service.base-url=http://localhost:8080")
        .withBean(
            UserClientRestClientCustomizer.class,
            () ->
                builder -> {
                  builder.requestInterceptor(
                      (request, body, execution) -> {
                        request.getHeaders().set("X-Test-Customized", "true");
                        return execution.execute(request, body);
                      });
                  serverReference.set(MockRestServiceServer.bindTo(builder).build());
                })
        .run(
            context -> {
              assertThat(context).hasSingleBean(UserClient.class);
              MockRestServiceServer server = serverReference.get();
              server
                  .expect(
                      request -> {
                        assertThat(request.getURI().toString())
                            .isEqualTo(
                                "http://localhost:8080/tyche-wealth/user-service/v1/auth/forgot-password");
                        assertThat(request.getHeaders().getFirst("X-Test-Customized"))
                            .isEqualTo("true");
                      })
                  .andRespond(withSuccess());

              context
                  .getBean(UserClient.class)
                  .forgotPassword(new ForgotPasswordRequestDto("investor@example.com"));

              server.verify();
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
