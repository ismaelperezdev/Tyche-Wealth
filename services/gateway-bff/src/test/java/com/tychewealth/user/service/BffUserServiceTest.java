package com.tychewealth.user.service;

import static com.tychewealth.constants.AuthApiTestConstants.TEST_EMAIL;
import static com.tychewealth.constants.AuthApiTestConstants.TEST_USERNAME;
import static com.tychewealth.constants.UserApiTestConstants.TEST_CURRENT_PASSWORD;
import static com.tychewealth.constants.UserApiTestConstants.TEST_TRUSTED_DEVICE_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_ACCESS_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_PASSWORD;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_REFRESH_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_UPDATED_USERNAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.session.BffSessionHelper;
import com.tychewealth.user.service.impl.BffUserServiceImpl;
import com.tychewealth.userclient.UserClient;
import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.userclient.dto.user.response.TrustedDeviceResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;

class BffUserServiceTest {
  private final UserClient userClient = org.mockito.Mockito.mock(UserClient.class);
  private final BffUserService userService =
      new BffUserServiceImpl(userClient, new BffSessionHelper());

  @Test
  void retrieveUserUsesSessionAccessTokenAndDoesNotCacheResponse() {
    var session = authenticatedSession();
    var request = requestFor(session);
    UserResponseDto user = new UserResponseDto(1L, TEST_EMAIL, TEST_USERNAME, LocalDateTime.now());
    when(userClient.retrieveUser(TEST_USER_ACCESS_TOKEN)).thenReturn(ResponseEntity.ok(user));

    var response = userService.retrieveUser(request);

    verify(userClient).retrieveUser(TEST_USER_ACCESS_TOKEN);
    assertThat(response).isEqualTo(user);
  }

  @Test
  void retrieveTrustedDevicesUsesSessionAccessTokenAndDoesNotCacheResponse() {
    var session = authenticatedSession();
    var request = requestFor(session);
    var devices =
        List.of(
            new TrustedDeviceResponseDto(
                7L,
                Instant.parse("2026-01-01T00:00:00Z"),
                null,
                Instant.parse("2027-01-01T00:00:00Z")));
    when(userClient.retrieveTrustedDevices(TEST_USER_ACCESS_TOKEN))
        .thenReturn(ResponseEntity.ok(devices));

    var response = userService.retrieveTrustedDevices(request);

    verify(userClient).retrieveTrustedDevices(TEST_USER_ACCESS_TOKEN);
    assertThat(response).isEqualTo(devices);
  }

  @Test
  void protectedAccountReadRequiresAnExistingAuthenticatedSession() {
    var request = new MockHttpServletRequest();

    assertThatThrownBy(() -> userService.retrieveUser(request))
        .isInstanceOf(AuthenticationCredentialsNotFoundException.class);
  }

  @Test
  void updateUserUsesSessionAccessTokenAndDoesNotCacheResponse() {
    var session = authenticatedSession();
    var request = requestFor(session);
    var update = new UserUpdateRequestDto(TEST_USER_UPDATED_USERNAME);
    var updatedUser =
        new UserResponseDto(1L, TEST_EMAIL, TEST_USER_UPDATED_USERNAME, LocalDateTime.now());
    when(userClient.updateUser(TEST_USER_ACCESS_TOKEN, update))
        .thenReturn(ResponseEntity.ok(updatedUser));

    var response = userService.updateUser(request, update);

    verify(userClient).updateUser(TEST_USER_ACCESS_TOKEN, update);
    assertThat(response).isEqualTo(updatedUser);
  }

  @Test
  void updatePasswordUsesSessionAccessTokenAndInvalidatesLocalSession() {
    var session = authenticatedSession();
    var request = requestFor(session);
    var update =
        new UserPasswordUpdateRequestDto(
            TEST_CURRENT_PASSWORD, TEST_USER_PASSWORD, TEST_USER_PASSWORD);
    when(userClient.updatePassword(TEST_USER_ACCESS_TOKEN, update))
        .thenReturn(ResponseEntity.noContent().build());

    userService.updatePassword(request, update);

    verify(userClient).updatePassword(TEST_USER_ACCESS_TOKEN, update);
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void deleteUserUsesSessionAccessTokenAndInvalidatesLocalSession() {
    var session = authenticatedSession();
    var request = requestFor(session);
    when(userClient.deleteUser(TEST_USER_ACCESS_TOKEN))
        .thenReturn(ResponseEntity.noContent().build());

    userService.deleteUser(request);

    verify(userClient).deleteUser(TEST_USER_ACCESS_TOKEN);
    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void deleteTrustedDeviceForwardsSessionAndDeviceCookiesAndReturnsRevocationCookie() {
    var session = authenticatedSession();
    var request = requestFor(session);
    when(userClient.deleteTrustedDevice(TEST_USER_ACCESS_TOKEN, 7L, TEST_TRUSTED_DEVICE_TOKEN))
        .thenReturn(
            ResponseEntity.noContent().header("Set-Cookie", "trusted_device=; Max-Age=0").build());

    var response = userService.deleteTrustedDevice(request, 7L, "trusted-token");

    verify(userClient).deleteTrustedDevice(TEST_USER_ACCESS_TOKEN, 7L, TEST_TRUSTED_DEVICE_TOKEN);
    assertThat(response).contains("trusted_device=; Max-Age=0");
    assertThat(session.isInvalid()).isFalse();
  }

  private MockHttpServletRequest requestFor(MockHttpSession session) {
    var request = new MockHttpServletRequest();
    request.setSession(session);
    return request;
  }

  private MockHttpSession authenticatedSession() {
    var session = new MockHttpSession();
    var user = new UserResponseDto(1L, TEST_EMAIL, TEST_USERNAME, LocalDateTime.now());
    session.setAttribute(
        BffAuthentication.SESSION_ATTRIBUTE,
        new BffAuthentication(TEST_USER_ACCESS_TOKEN, TEST_USER_REFRESH_TOKEN, user));
    return session;
  }
}
