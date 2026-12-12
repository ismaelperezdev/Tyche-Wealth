package com.tychewealth.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tychewealth.userclient.UserClient;
import com.tychewealth.userclient.config.UserClientAutoConfiguration;
import com.tychewealth.userclient.dto.auth.request.ForgotPasswordRequestDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@SpringBootTest(
    classes = {UserClientAutoConfiguration.class, BffUserClientConfiguration.class},
    properties = {
      "clients.user-service.base-url=http://localhost:8080",
      "app.security.bff-ip-forwarding.shared-secret="
    })
@Import(GatewayBffMockRestClientConfiguration.class)
class BffUserClientConfigurationWithoutSecretIntegrationTest {

  @Autowired private GatewayBffMockRestClientConfiguration.MockRestClientFixture mockTransport;
  @Autowired private UserClient userClient;

  @AfterEach
  void clearRequestContext() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void doesNotForwardTrustedMetadataWhenSharedSecretIsNotConfigured() {
    mockTransport.mockServer().reset();
    MockHttpServletRequest incomingRequest = new MockHttpServletRequest();
    incomingRequest.setRemoteAddr("198.51.100.27");
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incomingRequest));

    var mockServer = mockTransport.mockServer();
    mockServer
        .expect(
            request -> {
              assertThat(request.getHeaders().getFirst("X-Tyche-Client-IP")).isNull();
              assertThat(request.getHeaders().getFirst("X-Tyche-Internal-Secret")).isNull();
            })
        .andRespond(withSuccess());

    userClient.forgotPassword(new ForgotPasswordRequestDto("investor@example.com"));
    mockServer.verify();
  }
}
