package com.tychewealth.shared.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tychewealth.auth.controller.AuthApiConstants;
import com.tychewealth.auth.controller.AuthController;
import com.tychewealth.auth.service.BffAuthenticationService;
import com.tychewealth.shared.security.controller.CsrfTokenController;
import com.tychewealth.shared.security.dto.CsrfTokenResponse;
import com.tychewealth.shared.error.handler.ErrorHandler;
import com.tychewealth.shared.session.BffSessionLifetime;
import com.tychewealth.testconfig.BffMvcTestConfiguration;
import com.tychewealth.userclient.UserClient;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(
    classes = {
      BffSecurityConfiguration.class,
      ErrorHandler.class,
      AuthController.class,
      BffAuthenticationService.class,
      CsrfTokenController.class,
      BffMvcTestConfiguration.class
    })
@AutoConfigureMockMvc
class BffSecurityConfigurationIntegrationTest {
  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private BffSessionLifetime sessionLifetime;
  @Autowired private ApplicationContext applicationContext;
  @MockitoBean private UserClient userClient;

  @Test
  void registersTomcatSessionLimitAndCapacityErrorFilter() {
    assertThat(applicationContext.getBean("sessionCapacityExceptionFilter"))
        .isInstanceOf(FilterRegistrationBean.class);
    assertThat(applicationContext.getBean("tomcatSessionCapacityCustomizer"))
        .isInstanceOf(WebServerFactoryCustomizer.class);
  }

  @Test
  void rejectsAnonymousRequestsWithJsonWithoutRedirect() throws Exception {
    mockMvc
        .perform(post(AuthApiConstants.REFRESH_PATH).with(csrf()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("BFF-001"))
        .andExpect(jsonPath("$.type").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.description").value("Authentication is required"))
        .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
        .andExpect(
            header().string(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue()))
        .andExpect(header().doesNotExist("Location"))
        .andExpect(header().doesNotExist("WWW-Authenticate"));
  }

  @Test
  void rejectsMutationWithoutCsrf() throws Exception {
    mockMvc
        .perform(
            post(AuthApiConstants.LOGOUT_PATH)
                .session(authenticatedSession())
                .with(user("investor")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"))
        .andExpect(jsonPath("$.type").value("FORBIDDEN"));
  }

  @Test
  void loginIsAvailableAnonymouslyButStillRequiresCsrf() throws Exception {
    mockMvc
        .perform(post("/api/auth/login"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));

    mockMvc.perform(post("/api/auth/login").with(csrf())).andExpect(status().isBadRequest());
  }

  @Test
  void registrationIsAvailableAnonymouslyButStillRequiresCsrf() throws Exception {
    mockMvc
        .perform(post("/api/auth/register"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));

    mockMvc.perform(post("/api/auth/register").with(csrf())).andExpect(status().isBadRequest());
  }

  @Test
  void registrationVerificationIsAvailableAnonymouslyButStillRequiresCsrf() throws Exception {
    mockMvc
        .perform(post("/api/auth/verify-registration"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));

    mockMvc
        .perform(post("/api/auth/verify-registration").with(csrf()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void loginDeviceVerificationIsAvailableAnonymouslyButStillRequiresCsrf() throws Exception {
    mockMvc
        .perform(post("/api/auth/verify-login-device"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));

    mockMvc
        .perform(post("/api/auth/verify-login-device").with(csrf()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void forgotPasswordIsAvailableAnonymouslyButStillRequiresCsrf() throws Exception {
    mockMvc
        .perform(post("/api/auth/forgot-password"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));

    mockMvc
        .perform(post("/api/auth/forgot-password").with(csrf()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void resetPasswordIsAvailableAnonymouslyButStillRequiresCsrf() throws Exception {
    mockMvc
        .perform(post("/api/auth/reset-password"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));

    mockMvc
        .perform(post("/api/auth/reset-password").with(csrf()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void acceptsMutationWithCsrf() throws Exception {
    mockMvc
        .perform(
            post(AuthApiConstants.LOGOUT_PATH)
                .session(authenticatedSession())
                .with(user("investor"))
                .with(csrf()))
        .andExpect(status().isNoContent());
  }

  @Test
  void resendVerificationIsAvailableAnonymouslyButStillRequiresCsrf() throws Exception {
    mockMvc
        .perform(post("/api/auth/resend-verification"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));

    mockMvc
        .perform(post("/api/auth/resend-verification").with(csrf()))
        .andExpect(status().isBadRequest());
  }

  @Test
  void providesCsrfTokenToAnonymousBrowserWithoutCaching() throws Exception {
    MvcResult result =
        mockMvc
            .perform(get(CsrfTokenController.PATH))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
            .andExpect(jsonPath("$.headerName").value("X-CSRF-TOKEN"))
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andReturn();

    CsrfTokenResponse csrfToken =
        objectMapper.readValue(result.getResponse().getContentAsString(), CsrfTokenResponse.class);
    MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
    assertThat(session).isNotNull();
    sessionLifetime.recordAuthentication(session);

    mockMvc
        .perform(
            post(AuthApiConstants.LOGOUT_PATH)
                .session(session)
                .with(user("investor"))
                .header(csrfToken.headerName(), csrfToken.token()))
        .andExpect(status().isNoContent());
  }

  @Test
  void providesUsableCsrfTokenForTheSameBrowserSessionOnRepeatedRequests() throws Exception {
    MvcResult firstResponse =
        mockMvc.perform(get(CsrfTokenController.PATH)).andExpect(status().isOk()).andReturn();
    MockHttpSession session = (MockHttpSession) firstResponse.getRequest().getSession(false);
    CsrfTokenResponse firstToken =
        objectMapper.readValue(
            firstResponse.getResponse().getContentAsString(), CsrfTokenResponse.class);

    MvcResult secondResponse =
        mockMvc
            .perform(get(CsrfTokenController.PATH).session(session))
            .andExpect(status().isOk())
            .andReturn();
    sessionLifetime.recordAuthentication(session);
    CsrfTokenResponse secondToken =
        objectMapper.readValue(
            secondResponse.getResponse().getContentAsString(), CsrfTokenResponse.class);

    assertThat(secondResponse.getRequest().getSession(false)).isSameAs(session);
    assertThat(secondToken.headerName()).isEqualTo(firstToken.headerName());
    assertThat(secondToken.token()).isNotBlank();
    mockMvc
        .perform(
            post(AuthApiConstants.LOGOUT_PATH)
                .session(session)
                .with(user("investor"))
                .header(secondToken.headerName(), secondToken.token()))
        .andExpect(status().isNoContent());
  }

  @Test
  void rejectsCsrfTokenIssuedToAnotherBrowserSession() throws Exception {
    MvcResult tokenResponse =
        mockMvc.perform(get(CsrfTokenController.PATH)).andExpect(status().isOk()).andReturn();
    CsrfTokenResponse token =
        objectMapper.readValue(
            tokenResponse.getResponse().getContentAsString(), CsrfTokenResponse.class);
    MockHttpSession differentSession = new MockHttpSession();
    sessionLifetime.recordAuthentication(differentSession);

    mockMvc
        .perform(
            post(AuthApiConstants.LOGOUT_PATH)
                .session(differentSession)
                .with(user("investor"))
                .header(token.headerName(), token.token()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("BFF-002"));
  }

  @Test
  void rejectsAndInvalidatesSessionPastAbsoluteLifetime() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(
        BffSessionLifetime.AUTHENTICATED_AT_ATTRIBUTE,
        Instant.now().minus(Duration.ofHours(8)).minusSeconds(1));

    mockMvc
        .perform(
            post(AuthApiConstants.REFRESH_PATH)
                .session(session)
                .with(user("investor"))
                .with(csrf()))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("BFF-001"));

    assertThat(session.isInvalid()).isTrue();
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    sessionLifetime.recordAuthentication(session);
    return session;
  }
}
