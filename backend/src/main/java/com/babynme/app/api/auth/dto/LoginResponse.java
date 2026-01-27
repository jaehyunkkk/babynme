package com.babynme.app.api.auth.dto;

import com.babynme.app.api.user.dto.UserResponse;

public record LoginResponse(String accessToken, String refreshToken, UserResponse user) {}
