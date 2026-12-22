package com.tychewealth.user.mapper;

import com.tychewealth.user.dto.TrustedDeviceResponse;
import com.tychewealth.user.dto.UserPasswordUpdateRequest;
import com.tychewealth.user.dto.UserResponse;
import com.tychewealth.user.dto.UserUpdateRequest;
import com.tychewealth.userclient.dto.user.request.UserPasswordUpdateRequestDto;
import com.tychewealth.userclient.dto.user.request.UserUpdateRequestDto;
import com.tychewealth.userclient.dto.user.response.TrustedDeviceResponseDto;
import com.tychewealth.userclient.dto.user.response.UserResponseDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface UserMapper {
  UserResponse toUserResponse(UserResponseDto response);

  TrustedDeviceResponse toTrustedDeviceResponse(TrustedDeviceResponseDto response);

  UserUpdateRequestDto toUserUpdateRequestDto(UserUpdateRequest request);

  UserPasswordUpdateRequestDto toUserPasswordUpdateRequestDto(UserPasswordUpdateRequest request);
}
