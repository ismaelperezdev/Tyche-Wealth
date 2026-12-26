package com.tychewealth.user.controller;

import static com.tychewealth.constants.AuthApiTestConstants.TEST_EMAIL;
import static com.tychewealth.constants.UserApiTestConstants.TEST_CURRENT_PASSWORD;
import static com.tychewealth.constants.UserApiTestConstants.TEST_TRUSTED_DEVICE_TOKEN;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_PASSWORD;
import static com.tychewealth.constants.UserApiTestConstants.TEST_USER_UPDATED_USERNAME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tychewealth.shared.session.BffSessionCookieHelper;
import com.tychewealth.user.controller.impl.UserApiController;
import com.tychewealth.user.dto.TrustedDeviceResponse;
import com.tychewealth.user.dto.UserPasswordUpdateRequest;
import com.tychewealth.user.dto.UserResponse;
import com.tychewealth.user.dto.UserUpdateRequest;
import com.tychewealth.user.mapper.UserMapper;
import com.tychewealth.user.service.BffUserService;
import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.userclient.dto.user.response.TrustedDeviceResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

class UserControllerTest {
  private final BffUserService userService = mock(BffUserService.class);
  private final UserMapper userMapper = mock(UserMapper.class);
  private final BffSessionCookieHelper sessionCookieHelper = spy(new BffSessionCookieHelper(true));
  private final UserApiController controller =
      new UserApiController(userService, userMapper, sessionCookieHelper);
  private final HttpServletRequest servletRequest = mock(HttpServletRequest.class);
  private final LocalDateTime createdAt = LocalDateTime.of(2026, 1, 1, 0, 0);

  @Test
  void retrieveUserReturnsMappedBodyWithoutCaching() {
    var upstream = new UserResponseDto(1L, TEST_EMAIL, "investor", createdAt);
    var mapped = new UserResponse(1L, TEST_EMAIL, "investor", createdAt);
    when(userService.retrieveUser(servletRequest)).thenReturn(upstream);
    when(userMapper.toUserResponse(upstream)).thenReturn(mapped);

    var response = controller.retrieveUser(servletRequest);

    verify(userService).retrieveUser(servletRequest);
    verify(userMapper).toUserResponse(upstream);
    assertResponse(response, 200);
    assertThat(response.getBody()).isSameAs(mapped);
    assertThat(response.getHeaders()).doesNotContainKey(HttpHeaders.SET_COOKIE);
  }

  @Test
  void retrieveTrustedDevicesMapsEveryDeviceInOrderWithoutCaching() {
    Instant created = Instant.parse("2026-01-01T00:00:00Z");
    Instant expires = Instant.parse("2027-01-01T00:00:00Z");
    var first = new TrustedDeviceResponseDto(7L, created, null, expires);
    var second = new TrustedDeviceResponseDto(8L, created, created, expires);
    var mappedFirst = new TrustedDeviceResponse(7L, created, null, expires);
    var mappedSecond = new TrustedDeviceResponse(8L, created, created, expires);
    when(userService.retrieveTrustedDevices(servletRequest)).thenReturn(List.of(first, second));
    when(userMapper.toTrustedDeviceResponse(first)).thenReturn(mappedFirst);
    when(userMapper.toTrustedDeviceResponse(second)).thenReturn(mappedSecond);

    var response = controller.retrieveTrustedDevices(servletRequest);

    verify(userService).retrieveTrustedDevices(servletRequest);
    verify(userMapper).toTrustedDeviceResponse(first);
    verify(userMapper).toTrustedDeviceResponse(second);
    assertResponse(response, 200);
    assertThat(response.getBody()).containsExactly(mappedFirst, mappedSecond);
    assertThat(response.getHeaders()).doesNotContainKey(HttpHeaders.SET_COOKIE);
  }

  @Test
  void retrieveTrustedDevicesReturnsEmptyListWithoutMapping() {
    when(userService.retrieveTrustedDevices(servletRequest)).thenReturn(List.of());

    var response = controller.retrieveTrustedDevices(servletRequest);

    assertResponse(response, 200);
    assertThat(response.getBody()).isEmpty();
    verifyNoInteractions(userMapper);
  }

  @Test
  void updateUserMapsRequestAndResponseWithoutCaching() {
    var request = new UserUpdateRequest(TEST_USER_UPDATED_USERNAME);
    var upstreamRequest = new UserUpdateRequestDto(TEST_USER_UPDATED_USERNAME);
    var upstreamResponse =
        new UserResponseDto(1L, TEST_EMAIL, TEST_USER_UPDATED_USERNAME, createdAt);
    var mapped = new UserResponse(1L, TEST_EMAIL, TEST_USER_UPDATED_USERNAME, createdAt);
    when(userMapper.toUserUpdateRequestDto(request)).thenReturn(upstreamRequest);
    when(userService.updateUser(servletRequest, upstreamRequest)).thenReturn(upstreamResponse);
    when(userMapper.toUserResponse(upstreamResponse)).thenReturn(mapped);

    var response = controller.updateUser(request, servletRequest);

    verify(userMapper).toUserUpdateRequestDto(request);
    verify(userService).updateUser(servletRequest, upstreamRequest);
    verify(userMapper).toUserResponse(upstreamResponse);
    assertResponse(response, 200);
    assertThat(response.getBody()).isSameAs(mapped);
    assertThat(response.getHeaders()).doesNotContainKey(HttpHeaders.SET_COOKIE);
  }

  @Test
  void updatePasswordMapsRequestAndExpiresOnlySessionCookie() {
    var request =
        new UserPasswordUpdateRequest(
            TEST_CURRENT_PASSWORD, TEST_USER_PASSWORD, TEST_USER_PASSWORD);
    var upstreamRequest =
        new UserPasswordUpdateRequestDto(
            TEST_CURRENT_PASSWORD, TEST_USER_PASSWORD, TEST_USER_PASSWORD);
    when(userMapper.toUserPasswordUpdateRequestDto(request)).thenReturn(upstreamRequest);

    var response = controller.updatePassword(request, servletRequest);

    verify(userMapper).toUserPasswordUpdateRequestDto(request);
    verify(userService).updatePassword(servletRequest, upstreamRequest);
    assertResponse(response, 204);
    assertThat(response.getBody()).isNull();
    assertExpiredSessionCookie(response);
  }

  @Test
  void deleteUserExpiresOnlySessionCookie() {
    var response = controller.deleteUser(servletRequest);

    verify(userService).deleteUser(servletRequest);
    verifyNoInteractions(userMapper);
    assertResponse(response, 204);
    assertThat(response.getBody()).isNull();
    assertExpiredSessionCookie(response);
  }

  @Test
  void deleteTrustedDeviceForwardsTokenAndReturnsUnmodifiedUpstreamCookie() {
    String cookie = "trusted_device=; Max-Age=0; Path=/; HttpOnly; Secure; SameSite=Lax";
    when(userService.deleteTrustedDevice(servletRequest, 7L, TEST_TRUSTED_DEVICE_TOKEN))
        .thenReturn(Optional.of(cookie));

    var response = controller.deleteTrustedDevice(7L, TEST_TRUSTED_DEVICE_TOKEN, servletRequest);

    verify(userService).deleteTrustedDevice(servletRequest, 7L, TEST_TRUSTED_DEVICE_TOKEN);
    assertResponse(response, 204);
    assertThat(response.getBody()).isNull();
    assertThat(response.getHeaders().get(HttpHeaders.SET_COOKIE)).containsExactly(cookie);
    verifyNoInteractions(userMapper, sessionCookieHelper);
  }

  @Test
  void deleteTrustedDeviceForwardsAbsentTokenAndOmitsAbsentUpstreamCookie() {
    when(userService.deleteTrustedDevice(servletRequest, 8L, null)).thenReturn(Optional.empty());

    var response = controller.deleteTrustedDevice(8L, null, servletRequest);

    verify(userService).deleteTrustedDevice(servletRequest, 8L, null);
    assertResponse(response, 204);
    assertThat(response.getBody()).isNull();
    assertThat(response.getHeaders()).doesNotContainKey(HttpHeaders.SET_COOKIE);
    verifyNoInteractions(userMapper, sessionCookieHelper);
  }

  @Test
  void retrieveUserPropagatesDownstreamFailureWithoutMappingSuccess() {
    var failure = new IllegalStateException("User Service unavailable");
    when(userService.retrieveUser(servletRequest)).thenThrow(failure);

    assertThatThrownBy(() -> controller.retrieveUser(servletRequest)).isSameAs(failure);

    verifyNoInteractions(userMapper, sessionCookieHelper);
  }

  @Test
  void retrieveTrustedDevicesPropagatesDownstreamFailureWithoutMappingSuccess() {
    var failure = new IllegalStateException("User Service unavailable");
    when(userService.retrieveTrustedDevices(servletRequest)).thenThrow(failure);

    assertThatThrownBy(() -> controller.retrieveTrustedDevices(servletRequest)).isSameAs(failure);

    verifyNoInteractions(userMapper, sessionCookieHelper);
  }

  @Test
  void updateUserPropagatesDownstreamFailureWithoutMappingSuccess() {
    var request = new UserUpdateRequest("updated-investor");
    var upstreamRequest = new UserUpdateRequestDto("updated-investor");
    var failure = new IllegalStateException("User Service unavailable");
    when(userMapper.toUserUpdateRequestDto(request)).thenReturn(upstreamRequest);
    when(userService.updateUser(servletRequest, upstreamRequest)).thenThrow(failure);

    assertThatThrownBy(() -> controller.updateUser(request, servletRequest)).isSameAs(failure);

    verify(userMapper, never()).toUserResponse(any());
    verifyNoInteractions(sessionCookieHelper);
  }

  @Test
  void updatePasswordPropagatesDownstreamFailureWithoutExpiringSessionCookie() {
    var request =
        new UserPasswordUpdateRequest(
            TEST_CURRENT_PASSWORD, TEST_USER_PASSWORD, TEST_USER_PASSWORD);
    var upstreamRequest =
        new UserPasswordUpdateRequestDto(
            TEST_CURRENT_PASSWORD, TEST_USER_PASSWORD, TEST_USER_PASSWORD);
    var failure = new IllegalStateException("User Service unavailable");
    when(userMapper.toUserPasswordUpdateRequestDto(request)).thenReturn(upstreamRequest);
    doThrow(failure).when(userService).updatePassword(servletRequest, upstreamRequest);

    assertThatThrownBy(() -> controller.updatePassword(request, servletRequest)).isSameAs(failure);

    verifyNoInteractions(sessionCookieHelper);
  }

  @Test
  void deleteUserPropagatesDownstreamFailureWithoutExpiringSessionCookie() {
    var failure = new IllegalStateException("User Service unavailable");
    doThrow(failure).when(userService).deleteUser(servletRequest);

    assertThatThrownBy(() -> controller.deleteUser(servletRequest)).isSameAs(failure);

    verifyNoInteractions(userMapper, sessionCookieHelper);
  }

  @Test
  void deleteTrustedDevicePropagatesDownstreamFailureWithoutFabricatingCookie() {
    var failure = new IllegalStateException("User Service unavailable");
    when(userService.deleteTrustedDevice(servletRequest, 7L, "trusted-token")).thenThrow(failure);

    assertThatThrownBy(() -> controller.deleteTrustedDevice(7L, "trusted-token", servletRequest))
        .isSameAs(failure);

    verifyNoInteractions(userMapper, sessionCookieHelper);
  }

  private void assertResponse(ResponseEntity<?> response, int status) {
    assertThat(response.getStatusCode().value()).isEqualTo(status);
    assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
  }

  private void assertExpiredSessionCookie(ResponseEntity<?> response) {
    assertThat(response.getHeaders().get(HttpHeaders.SET_COOKIE)).hasSize(1);
    assertThat(response.getHeaders().getFirst(HttpHeaders.SET_COOKIE))
        .startsWith("TYCHE_SESSION=;")
        .contains("Max-Age=0", "Path=/", "HttpOnly", "Secure", "SameSite=Lax")
        .doesNotContain("trusted_device");
  }
}
