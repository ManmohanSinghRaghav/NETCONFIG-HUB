package com.netconfighub.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.netconfighub.audit.AuditLogService;
import com.netconfighub.user.UserAccount;
import com.netconfighub.user.UserRepository;
import com.netconfighub.user.UserRole;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private UserRepository users;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private JwtEncoder jwtEncoder;
    @Mock
    private AuditLogService auditLogs;

    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private AuthService service;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, passwordEncoder, authenticationManager, jwtEncoder, auditLogs, 3600);
    }

    @Test
    void registrationHashesPasswordAndCannotChoosePrivilegedRole() {
        when(users.existsByUsernameIgnoreCase("new-user")).thenReturn(false);
        when(users.existsByEmailIgnoreCase("new@example.test")).thenReturn(false);
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.register(new RegisterRequest("new-user", "new@example.test",
                "a-long-local-password"));

        assertThat(response.role()).isEqualTo(UserRole.VIEWER);
        org.mockito.ArgumentCaptor<UserAccount> saved = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getPasswordHash()).isNotEqualTo("a-long-local-password");
        assertThat(passwordEncoder.matches("a-long-local-password", saved.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void loginReturnsSignedBearerTokenAndAuditsSuccess() {
        UserAccount user = new UserAccount("operator", "operator@example.test", "hash", UserRole.OPERATOR);
        when(authenticationManager.authenticate(any())).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated("operator", null, java.util.List.of()));
        when(users.findByUsernameIgnoreCase("operator")).thenReturn(Optional.of(user));
        when(jwtEncoder.encode(any())).thenReturn(Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("operator")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build());

        AuthResponse response = service.login(new LoginRequest("operator", "password"));

        assertThat(response.accessToken()).isEqualTo("signed-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600);
        verify(auditLogs).recordForUser(user, "AUTHENTICATION_SUCCEEDED", "AUTH",
                user.getId() == null ? null : user.getId().toString(), "User authenticated successfully");
    }

    @Test
    void failedLoginIsAuditedAndRethrown() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad credentials"));

        assertThatThrownBy(() -> service.login(new LoginRequest("unknown", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
        verify(auditLogs).authenticationFailure();
        verify(jwtEncoder, never()).encode(any());
    }
}
