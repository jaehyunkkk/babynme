package com.babynme.app.config.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtTokenProvider {

    private final Key key;
    private final long accessMs;
    private final long refreshMs;

    public JwtTokenProvider(
            @Value("${security.jwt.secret}") String secret,
            @Value("${security.jwt.access-ms}") long accessMs,
            @Value("${security.jwt.refresh-ms}") long refreshMs
    ) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessMs = accessMs;
        this.refreshMs = refreshMs;
    }

    public String createAccessToken(UUID userId, String email, String nickname) {
        return createToken(userId, email, nickname, accessMs, "access");
    }

    public String createRefreshToken(UUID userId, String email) {
        return createToken(userId, email, null, refreshMs, "refresh");
    }

    private String createToken(UUID userId, String email, String nickname, long ttlMs, String typ) {
        long nowMs = System.currentTimeMillis();
        JwtBuilder builder = Jwts.builder()
                .setSubject(userId.toString())
                .claim("email", email)
                .setIssuedAt(new Date(nowMs))
                .setExpiration(new Date(nowMs + ttlMs))
                .signWith(key, SignatureAlgorithm.HS256);
        if ("access".equals(typ) && nickname != null && !nickname.isBlank()) {
            builder.claim("nickname", nickname);
        }
        builder.claim("typ", typ);
        return builder.compact();
    }

    public Claims parse(String token) {
        return Jwts.parserBuilder().setSigningKey(key).build()
                .parseClaimsJws(token).getBody();
    }

    public boolean validate(String token) {
        try {
            parse(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    public UUID getUserId(String token) {
        return UUID.fromString(parse(token).getSubject());
    }

    public String getType(String token) {
        Object v = parse(token).get("typ");
        return v == null ? "" : String.valueOf(v);
    }

    public OffsetDateTime getExpiry(String token) {
        return parse(token).getExpiration().toInstant().atOffset(ZoneOffset.UTC);
    }
}
