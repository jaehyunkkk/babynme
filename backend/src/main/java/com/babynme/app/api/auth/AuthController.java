package com.babynme.app.api.auth;

import com.babynme.app.api.auth.dto.LoginRequest;
import com.babynme.app.api.auth.dto.TokenResponse;
import com.babynme.app.api.auth.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REFRESH_COOKIE_NAME = "refreshToken";

    private final AuthService authService;

    // 운영 HTTPS면 true 권장. 로컬 http 테스트면 false 필요.
    @Value("${security.cookie.secure:false}")
    private boolean cookieSecure;

    @Value("${security.cookie.same-site:Lax}")
    private String sameSite;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody LoginRequest req) {
        var result = authService.login(req.email(), req.password());

        // refresh 만료시간을 maxAge로 변환 (대략적으로)
        long maxAgeSec = Duration.between(java.time.OffsetDateTime.now(), result.refreshExpiresAt()).getSeconds();
        if (maxAgeSec < 0) maxAgeSec = 0;

        ResponseCookie refreshCookie = ResponseCookie.from(REFRESH_COOKIE_NAME, result.refreshToken())
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/api/auth")   // refresh/logout에서만 쿠키 전송되게 제한(권장)
                .sameSite(sameSite)  // "Lax" or "None"(크로스사이트면 None + Secure 필요)
                .maxAge(maxAgeSec)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
                .body(new TokenResponse(result.accessToken()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(HttpServletRequest request) {
        String refreshToken = readCookie(request, REFRESH_COOKIE_NAME);
        String newAccess = authService.refresh(refreshToken);
        return ResponseEntity.ok(new TokenResponse(newAccess));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String refreshToken = readCookie(request, REFRESH_COOKIE_NAME);
        authService.logout(refreshToken);

        // 쿠키 삭제
        ResponseCookie deleteCookie = ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/api/auth")
                .sameSite(sameSite)
                .maxAge(0)
                .build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, deleteCookie.toString())
                .build();
    }

    private String readCookie(HttpServletRequest req, String name) {
        if (req.getCookies() == null) return null;
        for (var c : req.getCookies()) {
            if (name.equals(c.getName())) return c.getValue();
        }
        return null;
    }
}
