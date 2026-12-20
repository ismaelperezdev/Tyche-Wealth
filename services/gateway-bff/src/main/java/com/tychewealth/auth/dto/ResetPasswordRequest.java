package com.tychewealth.auth.dto;

public record ResetPasswordRequest(String token, String newPassword, String confirmNewPassword) {}
