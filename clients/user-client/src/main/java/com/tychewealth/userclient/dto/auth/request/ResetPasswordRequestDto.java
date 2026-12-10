package com.tychewealth.userclient.dto.auth.request;

public record ResetPasswordRequestDto(
    String token, String newPassword, String confirmNewPassword) {}
