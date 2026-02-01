package com.babynme.app.api.user.service;

import com.babynme.app.api.user.dto.PasswordChangeRequest;
import com.babynme.app.api.user.dto.UserResponse;
import com.babynme.app.api.user.dto.UserUpdateRequest;
import com.babynme.app.domain.token.repository.RefreshTokenRepository;
import com.babynme.app.domain.user.repository.UserRepository;
import com.babynme.app.infra.storage.StorageService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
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
    private final StorageService storageService;

    private static final Duration PROFILE_URL_TTL = Duration.ofMinutes(15);

    public UserService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       StorageService storageService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.storageService = storageService;
    }

    public UserResponse updateMe(UUID userId, UserUpdateRequest req, MultipartFile profileImage) {
        var user = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));

        if (req.nickname() != null) {
            user.setNickname(req.nickname());
        }
        if (profileImage != null && !profileImage.isEmpty()) {
            String key = buildProfileKey(userId, profileImage.getOriginalFilename());
            try {
                storageService.upload(key, profileImage);
            } catch (IOException e) {
                throw new ResponseStatusException(BAD_REQUEST, "Profile image upload failed");
            }
            user.setProfileImageUrl(key);
        }
        user.setUpdatedAt(OffsetDateTime.now());

        return toUserResponse(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getMe(UUID userId) {
        var user = userRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));
        return toUserResponse(user);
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
        // TODO: access token 무효화
        refreshTokenRepository.revokeAllByUserId(userId, now);
    }

    private UserResponse toUserResponse(com.babynme.app.domain.user.entity.UserEntity user) {
        String profileUrl = storageService.presignGetUrl(user.getProfileImageUrl(), PROFILE_URL_TTL);
        return new UserResponse(user.getEmail(), user.getNickname(), profileUrl);
    }

    private static String buildProfileKey(UUID userId, String originalFilename) {
        String extension = fileExtension(originalFilename);
        return "profiles/" + userId + "/" + UUID.randomUUID() + extension;
    }

    private static String fileExtension(String originalFilename) {
        if (originalFilename == null) {
            return ".bin";
        }
        int idx = originalFilename.lastIndexOf('.');
        if (idx < 0 || idx == originalFilename.length() - 1) {
            return ".bin";
        }
        return originalFilename.substring(idx);
    }
}
