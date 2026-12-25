package com.tychewealth.user.service;

import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.userclient.dto.user.response.TrustedDeviceResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;

public interface BffUserService {
  UserResponseDto retrieveUser(HttpServletRequest servletRequest);

  List<TrustedDeviceResponseDto> retrieveTrustedDevices(HttpServletRequest servletRequest);

  Optional<String> deleteTrustedDevice(
      HttpServletRequest servletRequest, Long deviceId, String trustedDeviceToken);

  UserResponseDto updateUser(HttpServletRequest servletRequest, UserUpdateRequestDto request);

  void updatePassword(HttpServletRequest servletRequest, UserPasswordUpdateRequestDto request);

  void deleteUser(HttpServletRequest servletRequest);
}
