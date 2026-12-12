package com.transtrack.core.shared.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Stateless REST security configuration with JWT verification and role-based route protection.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ObjectProvider<TokenVerifier> tokenVerifierProvider
    ) throws Exception {
        TokenVerifier tokenVerifier = tokenVerifierProvider.getIfAvailable();

        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/admin",
                                "/admin/**",
                                "/business/**",
                                "/partner/**",
                                "/owner/**",
                                "/driver/**",
                                "/customer/**",
                                "/portal/**",
                                "/favicon.ico",
                                "/api/v1/auth/**",
                                "/actuator/health"
                        ).permitAll()
                        .requestMatchers("/api/v1/admin/**")
                        .hasAnyRole("ADMIN_SUPER", "ADMIN_OPS", "ADMIN_FINANCE", "ADMIN_SUPPORT")
                        .anyRequest().authenticated()
                );

        if (tokenVerifier != null) {
            http.addFilterBefore(
                    new JwtAuthenticationFilter(tokenVerifier),
                    UsernamePasswordAuthenticationFilter.class
            );
        }

        return http.build();
    }
}
