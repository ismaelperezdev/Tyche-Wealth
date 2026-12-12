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
      "app.security.bff-ip-forwarding.shared-secret=test-bff-internal-secret"
    })
@Import(GatewayBffMockRestClientConfiguration.class)
class BffUserClientConfigurationIntegrationTest {
  private static final String SHARED_SECRET = "test-bff-internal-secret";
  private static final String USER_SERVICE_PATH =
      "/tyche-wealth/user-service/v1/auth/forgot-password";
  @Autowired private GatewayBffMockRestClientConfiguration.MockRestClientFixture mockTransport;
  @Autowired private UserClient userClient;

  @AfterEach
  void clearRequestContext() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void forwardsConnectionIpAndSecretInsteadOfBrowserSuppliedHeaders() {
    RequestContextHolder.resetRequestAttributes();
    mockTransport.mockServer().reset();
    MockHttpServletRequest incomingRequest = new MockHttpServletRequest();
    incomingRequest.setRemoteAddr("198.51.100.27");
    incomingRequest.addHeader("X-Tyche-Client-IP", "203.0.113.99");
    incomingRequest.addHeader("X-Tyche-Internal-Secret", "browser-forged-secret");
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incomingRequest));

    mockTransport
        .mockServer()
        .expect(
            request -> {
              assertThat(request.getURI().getPath()).isEqualTo(USER_SERVICE_PATH);
              assertThat(request.getHeaders().getFirst("X-Tyche-Client-IP"))
                  .isEqualTo("198.51.100.27");
              assertThat(request.getHeaders().getFirst("X-Tyche-Internal-Secret"))
                  .isEqualTo(SHARED_SECRET);
            })
        .andRespond(withSuccess());

    sendForgotPasswordRequest();
    mockTransport.mockServer().verify();
  }

  @Test
  void doesNotForwardTrustedMetadataWithoutAnIncomingServletRequest() {
    RequestContextHolder.resetRequestAttributes();
    mockTransport.mockServer().reset();
    mockTransport
        .mockServer()
        .expect(
            request -> {
              assertThat(request.getHeaders().getFirst("X-Tyche-Client-IP")).isNull();
              assertThat(request.getHeaders().getFirst("X-Tyche-Internal-Secret")).isNull();
            })
        .andRespond(withSuccess());

    sendForgotPasswordRequest();
    mockTransport.mockServer().verify();
  }

  private void sendForgotPasswordRequest() {
    userClient.forgotPassword(new ForgotPasswordRequestDto("investor@example.com"));
  }
}
