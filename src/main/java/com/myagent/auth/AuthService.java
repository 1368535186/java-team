package com.myagent.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();
    private final int sessionTtlHours;

    public AuthService(
            JdbcTemplate jdbcTemplate,
            @Value("${myagent.auth.session-ttl-hours}") int sessionTtlHours
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.sessionTtlHours = sessionTtlHours;
    }

    public Optional<AuthController.LoginResponse> login(String username, String password) {
        var accounts = jdbcTemplate.query(
                """
                        SELECT id, password_hash, display_name, status
                        FROM engineer_account
                        WHERE username = ?
                        """,
                (rs, rowNum) -> new AccountRow(
                        rs.getObject("id", UUID.class),
                        rs.getString("password_hash"),
                        rs.getString("display_name"),
                        rs.getString("status")
                ),
                username
        );
        if (accounts.isEmpty()) {
            return Optional.empty();
        }
        AccountRow account = accounts.get(0);
        if (!"ACTIVE".equals(account.status()) || !passwordEncoder.matches(password, account.passwordHash())) {
            return Optional.empty();
        }
        String token = newToken();
        jdbcTemplate.update(
                """
                        INSERT INTO auth_session (engineer_id, token_hash, expires_at)
                        VALUES (?, ?, ?)
                        """,
                account.id(),
                hashToken(token),
                Timestamp.from(Instant.now().plus(sessionTtlHours, ChronoUnit.HOURS))
        );
        return Optional.of(new AuthController.LoginResponse(token, account.displayName()));
    }

    private String newToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public void logout(String token) {
        jdbcTemplate.update(
                """
                        UPDATE auth_session
                        SET revoked_at = now()
                        WHERE token_hash = ?
                          AND revoked_at IS NULL
                        """,
                hashToken(token)
        );
    }

    public Optional<UUID> authenticate(String token) {
        var rows = jdbcTemplate.query(
                """
                        SELECT engineer_id
                        FROM auth_session
                        WHERE token_hash = ?
                          AND revoked_at IS NULL
                          AND expires_at > now()
                        """,
                (rs, rowNum) -> rs.getObject("engineer_id", UUID.class),
                hashToken(token)
        );
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    static String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private record AccountRow(UUID id, String passwordHash, String displayName, String status) {
    }
}
