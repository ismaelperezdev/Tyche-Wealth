package com.tychewealth.userclient.dto.user.response;

import java.time.LocalDateTime;

public record UserResponseDto(Long id, String email, String username, LocalDateTime createdAt) {}
