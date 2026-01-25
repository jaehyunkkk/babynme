package com.babynme.app.api.auth.dto;

public record SignupData(String email, String password, String nickname, String fcmToken) {}
