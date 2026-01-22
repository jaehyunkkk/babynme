package com.babynme.app.api.auth.dto;

// refreshToken은 쿠키로만 주고, 바디에는 access만 내려도 됨.
// 여기서는 access만 내려주는 형태(실무 흔함)
public record TokenResponse(String accessToken) {}
