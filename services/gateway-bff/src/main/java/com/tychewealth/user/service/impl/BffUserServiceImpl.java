package com.tychewealth.user.service.impl;

import com.tychewealth.auth.session.BffAuthentication;
import com.tychewealth.shared.session.BffSessionHelper;
import com.tychewealth.user.service.BffUserService;
import com.tychewealth.userclient.UserClient;
import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.userclient.dto.user.response.TrustedDeviceResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class BffUserServiceImpl implements BffUserService {
  private static final String USER_SERVICE_RESPONSE_BODY_REQUIRED =
      "User Service response body is required";

  private final UserClient userClient;
  private final BffSessionHelper sessionHelper;

  public BffUserServiceImpl(UserClient userClient, BffSessionHelper sessionHelper) {
    this.userClient = Objects.requireNonNull(userClient);
    this.sessionHelper = Objects.requireNonNull(sessionHelper);
  }

  @Override
  public UserResponseDto retrieveUser(HttpServletRequest servletRequest) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return Objects.requireNonNull(
          userClient.retrieveUser(authentication.accessToken()).getBody(),
          USER_SERVICE_RESPONSE_BODY_REQUIRED);
    }
  }

  @Override
  public List<TrustedDeviceResponseDto> retrieveTrustedDevices(HttpServletRequest servletRequest) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return Objects.requireNonNull(
          userClient.retrieveTrustedDevices(authentication.accessToken()).getBody(),
          USER_SERVICE_RESPONSE_BODY_REQUIRED);
    }
  }

  @Override
  public Optional<String> deleteTrustedDevice(
      HttpServletRequest servletRequest, Long deviceId, String trustedDeviceToken) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      var response =
          userClient.deleteTrustedDevice(
              authentication.accessToken(), deviceId, trustedDeviceToken);
      String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
      return StringUtils.hasText(setCookie) ? Optional.of(setCookie) : Optional.empty();
    }
  }

  @Override
  public UserResponseDto updateUser(
      HttpServletRequest servletRequest, UserUpdateRequestDto request) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      return Objects.requireNonNull(
          userClient.updateUser(authentication.accessToken(), request).getBody(),
          USER_SERVICE_RESPONSE_BODY_REQUIRED);
    }
  }

  @Override
  public void updatePassword(
      HttpServletRequest servletRequest, UserPasswordUpdateRequestDto request) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      userClient.updatePassword(authentication.accessToken(), request);
      sessionHelper.invalidateSession(session);
    }
  }

  @Override
  public void deleteUser(HttpServletRequest servletRequest) {
    var session = sessionHelper.requireSession(servletRequest);
    synchronized (session) {
      BffAuthentication authentication = sessionHelper.requireAuthentication(session);
      userClient.deleteUser(authentication.accessToken());
      sessionHelper.invalidateSession(session);
    }
  }
}
