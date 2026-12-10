package com.tychewealth.userclient.dto.user.request;

public record UserPasswordUpdateRequestDto(
    String currentPassword, String newPassword, String confirmNewPassword) {}
