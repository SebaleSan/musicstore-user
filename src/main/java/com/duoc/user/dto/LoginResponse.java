package com.duoc.user.dto;

import java.time.Instant;

public record LoginResponse(String token, Instant expiresAt, UserResponse user) {}
