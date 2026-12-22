package com.tychewealth.user.dto;

import java.time.LocalDateTime;

public record UserResponse(Long id, String email, String username, LocalDateTime createdAt) {}
