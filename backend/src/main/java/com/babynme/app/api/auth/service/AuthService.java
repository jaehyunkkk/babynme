package com.babynme.app.api.auth.service;

import com.babynme.app.config.security.JwtTokenProvider;
import com.babynme.app.domain.token.entity.RefreshTokenEntity;
import com.babynme.app.domain.token.repository.RefreshTokenRepository;
import com.babynme.app.domain.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.UUID;

@Service
@Transactional
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepo;
    private final RefreshTokenRepository rtRepo;
    private final JwtTokenProvider jwt;

    public AuthService(AuthenticationManager authenticationManager,
                       UserRepository userRepo,
                       RefreshTokenRepository rtRepo,
                       JwtTokenProvider jwt) {
        this.authenticationManager = authenticationManager;
        this.userRepo = userRepo;
        this.rtRepo = rtRepo;
        this.jwt = jwt;
    }

    public LoginResult login(String email, String password) {
        // 1) 정석: AuthenticationManager가 UserDetailsService + PasswordEncoder로 검증
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password)
        );

        // 2) 사용자 엔티티 조회 (userId 필요)
        var user = userRepo.findByEmailAndDeletedAtIsNull(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        // 3) 토큰 발급
        String access = jwt.createAccessToken(user.getUserId(), user.getEmail());
        String refresh = jwt.createRefreshToken(user.getUserId(), user.getEmail());

        // 4) refresh DB 저장
        RefreshTokenEntity e = new RefreshTokenEntity();
        e.setTokenId(UUID.randomUUID());
        e.setUser(user);
        e.setRefreshToken(refresh);
        e.setExpiresAt(jwt.getExpiry(refresh));
        e.setRevokedAt(null);
        e.setCreatedAt(OffsetDateTime.now());
        rtRepo.save(e);

        return new LoginResult(access, refresh, e.getExpiresAt());
    }

    public String refresh(String refreshToken) {
        if (!jwt.validate(refreshToken) || !"refresh".equals(jwt.getType(refreshToken))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        RefreshTokenEntity saved = rtRepo.findByRefreshToken(refreshToken)
                .filter(RefreshTokenEntity::isValidNow)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        var user = saved.getUser();
        if (user == null || !user.isActive()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);

        return jwt.createAccessToken(user.getUserId(), user.getEmail());
    }

    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return;
        rtRepo.revokeByToken(refreshToken, OffsetDateTime.now());
    }

    public record LoginResult(String accessToken, String refreshToken, OffsetDateTime refreshExpiresAt) {}
}
