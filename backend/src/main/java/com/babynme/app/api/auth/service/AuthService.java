package com.babynme.app.api.auth.service;

import com.babynme.app.api.user.dto.UserResponse;
import com.babynme.app.api.device.service.DeviceService;
import com.babynme.app.config.security.JwtTokenProvider;
import com.babynme.app.domain.token.entity.RefreshTokenEntity;
import com.babynme.app.domain.token.repository.RefreshTokenRepository;
import com.babynme.app.domain.user.repository.UserRepository;
import com.babynme.app.infra.storage.StorageService;
import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
@Transactional
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepo;
    private final RefreshTokenRepository rtRepo;
    private final JwtTokenProvider jwt;
    private final PasswordEncoder passwordEncoder;
    private final StorageService storageService;
    private final DeviceService deviceService;

    private static final Duration PROFILE_URL_TTL = Duration.ofMinutes(15);

    public AuthService(AuthenticationManager authenticationManager,
                       UserRepository userRepo,
                       RefreshTokenRepository rtRepo,
                       JwtTokenProvider jwt,
                       PasswordEncoder passwordEncoder,
                       StorageService storageService,
                       DeviceService deviceService) {
        this.authenticationManager = authenticationManager;
        this.userRepo = userRepo;
        this.rtRepo = rtRepo;
        this.jwt = jwt;
        this.passwordEncoder = passwordEncoder;
        this.storageService = storageService;
        this.deviceService = deviceService;
    }

    public LoginResult signupMultipart(com.babynme.app.api.auth.dto.SignupData data,
                                       MultipartFile profileImage,
                                       String deviceId,
                                       String platform) {
        if (userRepo.findByEmailAndDeletedAtIsNull(data.email()).isPresent()) {
            throw new ResponseStatusException(CONFLICT, "Email already exists");
        }

        var user = new com.babynme.app.domain.user.entity.UserEntity();
        user.setUserId(UUID.randomUUID());
        user.setEmail(data.email());
        user.setPassword(passwordEncoder.encode(data.password()));
        user.setNickname(data.nickname());
        // TODO: Save fcmToken after adding a column.
        String profileImageKey = null;
        if (profileImage != null && !profileImage.isEmpty()) {
            String key = buildProfileKey(user.getUserId(), profileImage.getOriginalFilename());
            try {
                storageService.upload(key, profileImage);
                profileImageKey = key;
            } catch (IOException e) {
                throw new ResponseStatusException(BAD_REQUEST, "Profile image upload failed");
            }
        }
        user.setProfileImageUrl(profileImageKey);
        OffsetDateTime now = OffsetDateTime.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        userRepo.save(user);

        String access = jwt.createAccessToken(user.getUserId(), user.getEmail(), user.getNickname());
        String refresh = jwt.createRefreshToken(user.getUserId(), user.getEmail());
        saveRefreshToken(user, refresh, deviceId, now);
        upsertDeviceToken(user.getUserId(), deviceId, platform, data.fcmToken());

        return new LoginResult(access, refresh, toUserResponse(user));
    }

    public LoginResult login(String email, String password, String fcmToken, String deviceId, String platform) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, password)
            );
        } catch (AuthenticationException e) {
            throw new ResponseStatusException(UNAUTHORIZED, "Invalid credentials");
        }

        var user = userRepo.findByEmailAndDeletedAtIsNull(email)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));

        String access = jwt.createAccessToken(user.getUserId(), user.getEmail(), user.getNickname());
        String refresh = jwt.createRefreshToken(user.getUserId(), user.getEmail());

        saveRefreshToken(user, refresh, deviceId, OffsetDateTime.now());
        upsertDeviceToken(user.getUserId(), deviceId, platform, fcmToken);

        return new LoginResult(access, refresh, toUserResponse(user));
    }

    public LoginResult refresh(String refreshToken, String deviceId) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ResponseStatusException(UNAUTHORIZED, "Refresh token invalid or revoked");
        }

        try {
            if (!"refresh".equals(jwt.getType(refreshToken))) {
                throw new ResponseStatusException(UNAUTHORIZED, "Refresh token invalid or revoked");
            }
        } catch (JwtException | IllegalArgumentException e) {
            throw new ResponseStatusException(UNAUTHORIZED, "Refresh token invalid or revoked");
        }

        OffsetDateTime now = OffsetDateTime.now();
        RefreshTokenEntity saved = rtRepo.findByRefreshTokenAndRevokedAtIsNullAndExpiresAtAfter(refreshToken, now)
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Refresh token invalid or revoked"));

        var user = saved.getUser();
        if (user == null || !user.isActive()) {
            throw new ResponseStatusException(NOT_FOUND, "User not found");
        }

        String access = jwt.createAccessToken(user.getUserId(), user.getEmail(), user.getNickname());
        String newRefresh = jwt.createRefreshToken(user.getUserId(), user.getEmail());

        rtRepo.revokeByToken(refreshToken, now);

        String nextDeviceId = (deviceId != null && !deviceId.isBlank()) ? deviceId : saved.getDeviceId();
        saveRefreshToken(user, newRefresh, nextDeviceId, now);

        return new LoginResult(access, newRefresh, null);
    }

    public void logout(UUID userId, String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "X-Device-ID required");
        }
        rtRepo.revokeByUserIdAndDeviceId(userId, deviceId, OffsetDateTime.now());
    }

    private UserResponse toUserResponse(com.babynme.app.domain.user.entity.UserEntity user) {
        String profileUrl = storageService.presignGetUrl(user.getProfileImageUrl(), PROFILE_URL_TTL);
        return new UserResponse(user.getEmail(), user.getNickname(), profileUrl);
    }

    private void saveRefreshToken(com.babynme.app.domain.user.entity.UserEntity user,
                                  String refreshToken,
                                  String deviceId,
                                  OffsetDateTime now) {
        String normalizedDeviceId = (deviceId == null || deviceId.isBlank()) ? null : deviceId;
        RefreshTokenEntity e = new RefreshTokenEntity();
        e.setTokenId(UUID.randomUUID());
        e.setUser(user);
        // TODO: Store refresh_token as a hash after migrating the column type/index strategy.
        e.setRefreshToken(refreshToken);
        e.setExpiresAt(jwt.getExpiry(refreshToken));
        e.setRevokedAt(null);
        e.setCreatedAt(now);
        e.setDeviceId(normalizedDeviceId);
        rtRepo.save(e);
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

    private void upsertDeviceToken(UUID userId, String deviceId, String platform, String fcmToken) {
        if (fcmToken == null || fcmToken.isBlank()) {
            return;
        }
        if (deviceId == null || deviceId.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "X-Device-ID required");
        }
        if (platform == null || platform.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "X-OS-Type required");
        }
        try {
            UUID deviceUuid = UUID.fromString(deviceId);
            deviceService.upsertFcmToken(userId, deviceUuid, platform, fcmToken);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid X-Device-ID");
        }
    }

    public record LoginResult(String accessToken, String refreshToken, UserResponse user) {}
}
