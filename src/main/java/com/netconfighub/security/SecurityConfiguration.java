package com.netconfighub.security;

import com.netconfighub.user.UserAccount;
import com.netconfighub.user.UserRepository;
import com.netconfighub.user.UserRole;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import com.netconfighub.user.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecretKey jwtSecretKey(@Value("${security.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must be at least 32 bytes");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey).macAlgorithm(MacAlgorithm.HS256).build();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        http.csrf(csrf -> csrf.ignoringRequestMatchers(
                        "/api/v1/**", "/actuator/**", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/api/v1/auth/register", "/api/v1/auth/login",
                                "/actuator/health", "/actuator/health/**",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/v1/users/**").hasRole("ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/devices")
                        .hasRole("ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.PUT, "/api/v1/devices/**")
                        .hasRole("ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/api/v1/devices/**")
                        .hasRole("ADMIN")
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/v1/devices/*/configurations")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(org.springframework.http.HttpMethod.POST,
                                "/api/v1/configurations/*/rollback/*",
                                "/api/v1/configurations/*/versions")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(org.springframework.http.HttpMethod.PUT, "/api/v1/configurations/**")
                        .hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/api/v1/configurations/**")
                        .hasRole("ADMIN")
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter(UserRepository users) {
        Converter<Jwt, Collection<GrantedAuthority>> authorities =
                jwt -> users.findByUsernameIgnoreCase(jwt.getSubject())
                        .<Collection<GrantedAuthority>>map(user -> List.of(
                                new SimpleGrantedAuthority("ROLE_" + user.getRole().name())))
                        .orElseGet(List::of);
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    CommandLineRunner bootstrapAdmin(UserRepository users, PasswordEncoder passwordEncoder,
                                     @Value("${INITIAL_ADMIN_USERNAME:}") String username,
                                     @Value("${INITIAL_ADMIN_EMAIL:}") String email,
                                     @Value("${INITIAL_ADMIN_PASSWORD:}") String password) {
        return args -> {
            if (username.isBlank() && email.isBlank() && password.isBlank()) {
                return;
            }
            if (username.isBlank() || email.isBlank() || password.length() < 12) {
                throw new IllegalStateException(
                        "Set INITIAL_ADMIN_USERNAME, INITIAL_ADMIN_EMAIL, and a 12-character INITIAL_ADMIN_PASSWORD together");
            }
            var existingUsername = users.findByUsernameIgnoreCase(username);
            var existingEmail = users.findByEmailIgnoreCase(email);
            if (existingUsername.isPresent() || existingEmail.isPresent()) {
                if (existingUsername.isPresent() && existingEmail.isPresent()
                        && existingUsername.get().getId().equals(existingEmail.get().getId())
                        && existingUsername.get().getRole() == UserRole.ADMIN) {
                    return;
                }
                throw new IllegalStateException("Bootstrap administrator username or email is already in use");
            }
            try {
                users.save(new UserAccount(username, email, passwordEncoder.encode(password), UserRole.ADMIN));
            } catch (DataIntegrityViolationException concurrentBootstrap) {
                var createdByUsername = users.findByUsernameIgnoreCase(username);
                var createdByEmail = users.findByEmailIgnoreCase(email);
                if (createdByUsername.isEmpty() || createdByEmail.isEmpty()
                        || !createdByUsername.get().getId().equals(createdByEmail.get().getId())
                        || createdByUsername.get().getRole() != UserRole.ADMIN) {
                    throw concurrentBootstrap;
                }
            }
        };
    }
}
