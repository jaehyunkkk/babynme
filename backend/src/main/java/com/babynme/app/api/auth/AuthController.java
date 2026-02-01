package com.babynme.app.api.auth;

import com.babynme.app.api.auth.dto.LoginRequest;
import com.babynme.app.api.auth.dto.RefreshRequest;
import com.babynme.app.api.auth.dto.SignupData;
import com.babynme.app.api.auth.dto.LoginResponse;
import com.babynme.app.api.auth.dto.TokenResponse;
import com.babynme.app.api.auth.service.AuthService;
import com.babynme.app.config.security.CustomUserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping({"/api/v1/auth"})
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping(value = "/signup", consumes = "multipart/form-data")
    public ResponseEntity<LoginResponse> signup(
            @RequestPart("data") SignupData data,
            @RequestPart(value = "profile_image", required = false) MultipartFile profileImage,
            @RequestHeader(value = "X-Device-ID", required = false) String deviceId,
            @RequestHeader(value = "X-OS-Type", required = false) String platform
    ) {
        var result = authService.signupMultipart(data, profileImage, deviceId, platform);
        return ResponseEntity.status(HttpStatus.CREATED).body(new LoginResponse(
                result.accessToken(),
                result.refreshToken(),
                result.user()
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @RequestBody LoginRequest req,
            @RequestHeader(value = "X-Device-ID", required = false) String deviceId,
            @RequestHeader(value = "X-OS-Type", required = false) String platform
    ) {
        System.out.println("AuthController.login called with email: " + req.email() + ", deviceId: " + deviceId);
        var result = authService.login(req.email(), req.password(), req.fcmToken(), deviceId, platform);
        return ResponseEntity.ok(new LoginResponse(
                result.accessToken(),
                result.refreshToken(),
                result.user()
        ));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @RequestBody RefreshRequest req,
            @RequestHeader(value = "X-Device-ID", required = false) String deviceId
    ) {
        // TODO: refresh 요청 형식 확인
        var result = authService.refresh(req.refreshToken(), deviceId);
        return ResponseEntity.ok(new TokenResponse(
                result.accessToken(),
                result.refreshToken()
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @AuthenticationPrincipal CustomUserPrincipal principal,
            @RequestHeader("X-Device-ID") String deviceId
    ) {
        authService.logout(principal.getUserId(), deviceId);
        return ResponseEntity.ok().build();
    }
}
