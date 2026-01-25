package com.babynme.app.api.auth.dto;

public record LoginRequest(String email, String password, String fcmToken) {}
