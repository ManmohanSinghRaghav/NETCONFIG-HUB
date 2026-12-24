package com.netconfighub.auth;

import com.netconfighub.common.DuplicateResourceException;
import com.netconfighub.audit.AuditLogService;
import com.netconfighub.user.UserAccount;
import com.netconfighub.user.UserRepository;
import com.netconfighub.user.UserResponse;
import com.netconfighub.user.UserRole;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtEncoder jwtEncoder;
    private final AuditLogService auditLogs;
    private final long expirationSeconds;

    public AuthService(UserRepository users,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       JwtEncoder jwtEncoder,
                       AuditLogService auditLogs,
                       @Value("${security.jwt.expiration-seconds}") long expirationSeconds) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtEncoder = jwtEncoder;
        this.auditLogs = auditLogs;
        this.expirationSeconds = expirationSeconds;
    }

    public UserResponse register(RegisterRequest request) {
        if (users.existsByUsernameIgnoreCase(request.username())
                || users.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateResourceException("A user with this username or email already exists");
        }
        UserAccount user = users.save(new UserAccount(request.username(), request.email(),
                passwordEncoder.encode(request.password()), UserRole.VIEWER));
        auditLogs.recordForUser(user, "USER_REGISTERED", "USER", resourceId(user),
                "Registered user " + user.getUsername());
        return UserResponse.from(user);
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.usernameOrEmail(), request.password()));
        } catch (org.springframework.security.core.AuthenticationException exception) {
            auditLogs.authenticationFailure();
            throw exception;
        }
        String username = authentication.getName();
        UserAccount user = users.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));
        auditLogs.recordForUser(user, "AUTHENTICATION_SUCCEEDED", "AUTH", resourceId(user),
                "User authenticated successfully");
        Instant issuedAt = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("netconfig-hub")
                .subject(username)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(expirationSeconds))
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthResponse(token, "Bearer", expirationSeconds);
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(String username) {
        UserAccount user = users.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new IllegalStateException("Authenticated user no longer exists"));
        return UserResponse.from(user);
    }

    private String resourceId(UserAccount user) {
        return user.getId() == null ? null : user.getId().toString();
    }
}
