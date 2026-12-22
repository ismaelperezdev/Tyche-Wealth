package com.tychewealth.user.dto;

public record UserPasswordUpdateRequest(
    String currentPassword, String newPassword, String confirmNewPassword) {}
