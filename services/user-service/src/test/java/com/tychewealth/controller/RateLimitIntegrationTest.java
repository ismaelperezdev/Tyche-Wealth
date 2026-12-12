package com.tychewealth.controller;

import static com.tychewealth.constants.ApiConstants.AUTH_LOGIN_URL;
import static com.tychewealth.constants.AuthConstants.AUTHORIZATION_HEADER;
import static com.tychewealth.constants.AuthConstants.TOKEN_TYPE_BEARER_PREFIX;
import static com.tychewealth.constants.TestConstants.TEST_EMAIL_VALID;
import static com.tychewealth.constants.TestConstants.TEST_PASSWORD_VALID;
import static com.tychewealth.constants.TestConstants.TEST_USERNAME_VALID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.config.AuthIntegrationTestConfig;
import com.tychewealth.config.AuthRateLimitConfig;
import com.tychewealth.dto.ratelimit.AuthRateLimitPropertiesDto;
import com.tychewealth.dto.user.UserResponseDto;
import com.tychewealth.entity.UserEntity;
import com.tychewealth.error.handler.ErrorDefinition;
import com.tychewealth.ratelimit.support.AuthRateLimitKey;
import com.tychewealth.security.support.TrustedClientIpResolver;
import com.tychewealth.service.UserService;
import com.tychewealth.service.token.AccessTokenCodec;
import com.tychewealth.testdata.EntityBuilder;
import com.tychewealth.testdata.RateLimitScenario;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(classes = AuthIntegrationTestConfig.class)
@ContextConfiguration(initializers = AuthIntegrationTestConfig.Initializer.class)
@AutoConfigureMockMvc
class RateLimitIntegrationTest {
  private static final String BFF_INTERNAL_SHARED_SECRET = "test-bff-internal-secret";
  private static final String REMOTE_ADDRESS = "203.0.113.10";

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private AuthRateLimitConfig rateLimitConfig;
  @Autowired private AuthRateLimitPropertiesDto rateLimitProperties;
  @Autowired private AccessTokenCodec accessTokenCodec;
  @Autowired private UserService userService;
  private UserEntity authenticatedUser;

  @BeforeEach
  void resetRateLimits() {
    rateLimitConfig.resetAll();
    authenticatedUser =
        EntityBuilder.buildUser(TEST_EMAIL_VALID, TEST_USERNAME_VALID, TEST_PASSWORD_VALID);
    authenticatedUser.setId(1L);
    UserResponseDto userResponse =
        new UserResponseDto(1L, TEST_EMAIL_VALID, TEST_USERNAME_VALID, LocalDateTime.now());
    when(userService.retrieve(anyLong())).thenReturn(userResponse);
    when(userService.retrieveTrustedDevices(anyLong())).thenReturn(List.of());
    when(userService.deleteTrustedDevice(anyLong(), anyLong())).thenReturn(Optional.empty());
    when(userService.update(anyLong(), any())).thenReturn(userResponse);
    when(userService.updatePassword(anyLong(), any(), any())).thenReturn(1L);
    when(userService.delete(anyLong(), any())).thenReturn(1L);
  }

  @ParameterizedTest(name = "{0} endpoint enforces the configured rate limit")
  @MethodSource("com.tychewealth.testdata.RateLimitTestData#rateLimitedEndpoints")
  void rateLimitedEndpointReturnsStandardError(RateLimitScenario scenario) throws Exception {
    long quota =
        rateLimitProperties.ruleFor(AuthRateLimitKey.valueOf(scenario.ruleKey())).maxRequests();

    for (int requestNumber = 1; requestNumber <= quota; requestNumber++) {
      int statusCode = performScenario(scenario).andReturn().getResponse().getStatus();
      if (scenario.expectedStatus() != null) {
        assertEquals(
            scenario.expectedStatus(),
            statusCode,
            scenario.operation() + " returned an unexpected status before reaching its quota");
      } else {
        assertTrue(
            statusCode < 500 && statusCode != 429,
            scenario.operation()
                + " failed before reaching its configured quota with "
                + statusCode);
      }
    }

    performScenario(scenario)
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value(ErrorDefinition.RATE_LIMITED.getCode()))
        .andExpect(jsonPath("$.type").value(ErrorDefinition.RATE_LIMITED.getType()))
        .andExpect(jsonPath("$.description").value(ErrorDefinition.RATE_LIMITED.getDescription()));
  }

  @Test
  void trustedForwardedIpsHaveIndependentRateLimits() throws Exception {
    performLoginFromBff("198.51.100.10", BFF_INTERNAL_SHARED_SECRET);
    performLoginFromBff("198.51.100.10", BFF_INTERNAL_SHARED_SECRET);
    performLoginFromBff("198.51.100.10", BFF_INTERNAL_SHARED_SECRET)
        .andExpect(status().isTooManyRequests());

    int statusCode =
        performLoginFromBff("198.51.100.11", BFF_INTERNAL_SHARED_SECRET)
            .andReturn()
            .getResponse()
            .getStatus();
    assertTrue(statusCode != 429);
  }

  @Test
  void ignoresForwardedIpsWithoutValidInternalSecret() throws Exception {
    performLoginFromBff("198.51.100.10", null);
    performLoginFromBff("198.51.100.10", null);

    performLoginFromBff("198.51.100.11", "wrong-secret").andExpect(status().isTooManyRequests());
  }

  private org.springframework.test.web.servlet.ResultActions performLoginFromBff(
      String forwardedClientIp, String internalSecret) throws Exception {
    MockHttpServletRequestBuilder requestBuilder =
        post(AUTH_LOGIN_URL)
            .with(
                request -> {
                  request.setRemoteAddr(REMOTE_ADDRESS);
                  return request;
                })
            .header(TrustedClientIpResolver.CLIENT_IP_HEADER, forwardedClientIp)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                """
                {"email":"%s","password":"%s"}
                """
                    .formatted(TEST_EMAIL_VALID, TEST_PASSWORD_VALID));
    if (internalSecret != null) {
      requestBuilder.header(TrustedClientIpResolver.INTERNAL_SECRET_HEADER, internalSecret);
    }
    return mockMvc.perform(requestBuilder);
  }

  private org.springframework.test.web.servlet.ResultActions performScenario(
      RateLimitScenario scenario) throws Exception {
    var requestBuilder = request(scenario.method(), scenario.path());
    if (scenario.authenticated()) {
      String token =
          accessTokenCodec
              .generateToken(authenticatedUser, com.tychewealth.enums.AccessTokenType.ACCESS)
              .token();
      requestBuilder.header(AUTHORIZATION_HEADER, TOKEN_TYPE_BEARER_PREFIX + token);
    }
    if (scenario.request() != null) {
      requestBuilder
          .contentType(MediaType.APPLICATION_JSON)
          .content(objectMapper.writeValueAsString(scenario.request()));
    }
    return mockMvc.perform(requestBuilder);
  }
}
