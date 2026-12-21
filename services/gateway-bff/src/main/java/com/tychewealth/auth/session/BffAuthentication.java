package com.tychewealth.auth.session;

import com.tychewealth.userclient.dto.user.response.UserResponseDto;

/** Authentication data held only in the BFF's server-side HTTP session. */
public record BffAuthentication(String accessToken, String refreshToken, UserResponseDto user) {
  public static final String SESSION_ATTRIBUTE = BffAuthentication.class.getName();
}
