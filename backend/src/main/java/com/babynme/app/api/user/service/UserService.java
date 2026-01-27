package com.babynme.app.api.user.service;

import com.babynme.app.api.user.dto.PasswordChangeRequest;
import com.babynme.app.api.user.dto.UserResponse;
import com.babynme.app.api.user.dto.UserUpdateRequest;
import com.babynme.app.domain.token.repository.RefreshTokenRepository;
import com.babynme.app.domain.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse updateMe(UUID userId, UserUpdateRequest req) {
        var user = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));

        user.setNickname(req.nickname());
        // TODO: Update after S3 upload is integrated.
        user.setProfileImageUrl(req.profileImageUrl());
        user.setUpdatedAt(OffsetDateTime.now());

        return new UserResponse(user.getEmail(), user.getNickname(), user.getProfileImageUrl());
    }

    @Transactional(readOnly = true)
    public UserResponse getMe(UUID userId) {
        var user = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
        return new UserResponse(user.getEmail(), user.getNickname(), user.getProfileImageUrl());
    }

    public void softDeleteMe(UUID userId) {
        var user = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
        OffsetDateTime now = OffsetDateTime.now();
        user.setDeletedAt(now);
        user.setUpdatedAt(now);
        refreshTokenRepository.revokeAllByUserId(userId, now);
    }

    public void changePassword(UUID userId, PasswordChangeRequest req) {
        if (!req.newPassword().equals(req.newPasswordConfirm())) {
            throw new ResponseStatusException(BAD_REQUEST, "Password confirmation does not match");
        }

        var user = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));

        if (!passwordEncoder.matches(req.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(UNAUTHORIZED, "Invalid credentials");
        }

        user.setPassword(passwordEncoder.encode(req.newPassword()));
        OffsetDateTime now = OffsetDateTime.now();
        user.setUpdatedAt(now);
        refreshTokenRepository.revokeAllByUserId(userId, now);
    }
}
