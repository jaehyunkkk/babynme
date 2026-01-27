package com.babynme.app.api.user.dto;

public record PasswordChangeRequest(String currentPassword, String newPassword, String newPasswordConfirm) {}
