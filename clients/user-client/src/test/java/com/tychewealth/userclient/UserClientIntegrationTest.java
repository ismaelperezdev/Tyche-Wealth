package com.tychewealth.userclient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tychewealth.userclient.dto.auth.request.ForgotPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.LoginRequestDto;
import com.tychewealth.userclient.dto.auth.request.RefreshTokenRequestDto;
import com.tychewealth.userclient.dto.auth.request.RegisterRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResendVerificationEmailRequestDto;
import com.tychewealth.userclient.dto.auth.request.ResetPasswordRequestDto;
import com.tychewealth.userclient.dto.auth.request.VerificationTokenRequestDto;
import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class UserClientIntegrationTest {

  private MockRestServiceServer server;
  private UserClient userClient;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://user-service.test");
    server = MockRestServiceServer.bindTo(builder).build();
    userClient = new UserClient(builder.build());
  }

  @Test
  void loginReturnsTokensAndTrustedDeviceCookieFromUserService() {
    server
        .expect(requestTo("http://user-service.test/tyche-wealth/user-service/v1/auth/login"))
        .andExpect(method(org.springframework.http.HttpMethod.POST))
        .andExpect(
            content()
                .json(
                    """
                    {"email":"investor@example.com","password":"Password123!"}
                    """,
                    true))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.COOKIE))
                    .isEqualTo("trusted_device=device-token"))
        .andRespond(
            withSuccess(
                    """
                    {
                      "tokenType":"Bearer",
                      "accessToken":"access-token",
                      "refreshToken":"refresh-token",
                      "expiresIn":300,
                      "user":{"id":12,"email":"investor@example.com","username":"investor"}
                    }
                    """,
                    MediaType.APPLICATION_JSON)
                .header(HttpHeaders.SET_COOKIE, "trusted_device=device-token; HttpOnly"));

    var response =
        userClient.login(
            new LoginRequestDto("investor@example.com", "Password123!"), "device-token");

    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().accessToken()).isEqualTo("access-token");
    assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
        .isEqualTo("trusted_device=device-token; HttpOnly");
    server.verify();
  }

  @Test
  void loginOmitsTrustedDeviceCookieWhenDeviceHasNotBeenVerified() {
    server
        .expect(requestTo("http://user-service.test/tyche-wealth/user-service/v1/auth/login"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            request -> assertThat(request.getHeaders().getFirst(HttpHeaders.COOKIE)).isNull())
        .andRespond(withSuccess());

    userClient.login(new LoginRequestDto("investor@example.com", "Password123!"), null);

    server.verify();
  }

  @Test
  void registrationAndVerificationEndpointsUseTheirExpectedRoutes() {
    expectPost(
        "/tyche-wealth/user-service/v1/auth/verify-registration",
        """
        {"token":"registration-token"}
        """);
    server
        .expect(
            requestTo(
                "http://user-service.test/tyche-wealth/user-service/v1/auth/verify-login-device"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            content()
                .json(
                    """
                    {"token":"device-token"}
                    """,
                    true))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.COOKIE))
                    .isEqualTo("trusted_device=device-token"))
        .andRespond(withSuccess());
    expectPost(
        "/tyche-wealth/user-service/v1/auth/resend-verification",
        """
        {"email":"investor@example.com"}
        """);
    server
        .expect(requestTo("http://user-service.test/tyche-wealth/user-service/v1/auth/register"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            content()
                .json(
                    """
                    {"email":"investor@example.com","username":"investor","password":"Password123!"}
                    """,
                    true))
        .andRespond(
            withSuccess(
                """
                {"id":12,"email":"investor@example.com","username":"investor"}
                """,
                MediaType.APPLICATION_JSON));

    userClient.verifyRegistration(new VerificationTokenRequestDto("registration-token"));
    userClient.verifyLoginDevice(new VerificationTokenRequestDto("device-token"), "device-token");
    userClient.resendVerificationEmail(
        new ResendVerificationEmailRequestDto("investor@example.com"));
    var response =
        userClient.register(
            new RegisterRequestDto("investor@example.com", "investor", "Password123!"));

    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().id()).isEqualTo(12L);
    server.verify();
  }

  @Test
  void passwordRecoveryEndpointsPostRequestsToExpectedRoutes() {
    expectPost(
        "/tyche-wealth/user-service/v1/auth/forgot-password",
        """
        {"email":"investor@example.com"}
        """);
    expectPost(
        "/tyche-wealth/user-service/v1/auth/reset-password",
        """
        {"token":"reset-token","newPassword":"NewPassword123!","confirmNewPassword":"NewPassword123!"}
        """);

    userClient.forgotPassword(new ForgotPasswordRequestDto("investor@example.com"));
    userClient.resetPassword(
        new ResetPasswordRequestDto("reset-token", "NewPassword123!", "NewPassword123!"));

    server.verify();
  }

  @Test
  void refreshAndLogoutUseExpectedRoutesAndLogoutForwardsBearerToken() {
    server
        .expect(requestTo("http://user-service.test/tyche-wealth/user-service/v1/auth/refresh"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            content()
                .json(
                    """
                    {"refreshToken":"refresh-token"}
                    """,
                    true))
        .andRespond(
            withSuccess(
                """
                {"accessToken":"new-access-token","refreshToken":"new-refresh-token","expiresIn":300}
                """,
                MediaType.APPLICATION_JSON));
    expectAuthenticated(
        HttpMethod.POST,
        "/tyche-wealth/user-service/v1/auth/logout",
        "access-token",
        """
        {"refreshToken":"refresh-token"}
        """);

    var response = userClient.refresh(new RefreshTokenRequestDto("refresh-token"));
    userClient.logout("access-token", new RefreshTokenRequestDto("refresh-token"));

    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().accessToken()).isEqualTo("new-access-token");
    server.verify();
  }

  @Test
  void authenticatedUserEndpointsForwardBearerTokenAndUseExpectedRoutes() {
    server
        .expect(requestTo("http://user-service.test/tyche-wealth/user-service/v1/user/me"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andRespond(
            withSuccess(
                """
                {"id":12,"email":"investor@example.com","username":"investor"}
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(
            requestTo(
                "http://user-service.test/tyche-wealth/user-service/v1/user/me/trusted-devices"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andRespond(
            withSuccess(
                """
                [{"id":4,"createdAt":"2026-01-01T10:00:00Z","lastUsedAt":"2026-01-02T10:00:00Z","expiresAt":"2026-02-01T10:00:00Z"}]
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(
            requestTo(
                "http://user-service.test/tyche-wealth/user-service/v1/user/me/trusted-devices/4"))
        .andExpect(method(HttpMethod.DELETE))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.COOKIE))
                    .isEqualTo("trusted_device=current-device-token"))
        .andRespond(
            withSuccess()
                .header(HttpHeaders.SET_COOKIE, "trusted_device=; Max-Age=0; Path=/; HttpOnly"));
    server
        .expect(requestTo("http://user-service.test/tyche-wealth/user-service/v1/user/me"))
        .andExpect(method(HttpMethod.PATCH))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer access-token"))
        .andExpect(content().json("{\"username\":\"updated\"}", true))
        .andRespond(
            withSuccess(
                """
                {"id":12,"email":"investor@example.com","username":"updated"}
                """,
                MediaType.APPLICATION_JSON));
    expectAuthenticated(
        HttpMethod.PATCH,
        "/tyche-wealth/user-service/v1/user/me/password",
        "access-token",
        """
        {"currentPassword":"Current123!","newPassword":"NewPassword123!","confirmNewPassword":"NewPassword123!"}
        """);
    expectAuthenticated(HttpMethod.DELETE, "/tyche-wealth/user-service/v1/user/me", "access-token");

    var user = userClient.retrieveUser("access-token");
    var devices = userClient.retrieveTrustedDevices("access-token");
    var deletion = userClient.deleteTrustedDevice("access-token", 4L, "current-device-token");
    var updated = userClient.updateUser("access-token", new UserUpdateRequestDto("updated"));
    userClient.updatePassword(
        "access-token",
        new UserPasswordUpdateRequestDto("Current123!", "NewPassword123!", "NewPassword123!"));
    userClient.deleteUser("access-token");

    assertThat(user.getBody()).isNotNull();
    assertThat(user.getBody().username()).isEqualTo("investor");
    assertThat(devices.getBody()).hasSize(1);
    assertThat(deletion.getHeaders().getFirst(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    assertThat(updated.getBody()).isNotNull();
    assertThat(updated.getBody().username()).isEqualTo("updated");
    server.verify();
  }

  private void expectPost(String path, String requestBody) {
    server
        .expect(requestTo("http://user-service.test" + path))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().json(requestBody, true))
        .andRespond(withSuccess());
  }

  private void expectAuthenticated(HttpMethod method, String path, String token) {
    server
        .expect(requestTo("http://user-service.test" + path))
        .andExpect(method(method))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer " + token))
        .andRespond(withSuccess());
  }

  private void expectAuthenticated(
      HttpMethod method, String path, String token, String requestBody) {
    server
        .expect(requestTo("http://user-service.test" + path))
        .andExpect(method(method))
        .andExpect(
            request ->
                assertThat(request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))
                    .isEqualTo("Bearer " + token))
        .andExpect(content().json(requestBody, true))
        .andRespond(withSuccess());
  }
}
