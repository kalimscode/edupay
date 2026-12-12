package com.edupay.notification_service.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import java.util.UUID;

@Configuration
public class MonitoringSecurityConfig {

    @Bean
    @Order(0)
    public SecurityFilterChain monitoringSecurityFilterChain(
            HttpSecurity http
    ) throws Exception {

        return http
                .securityMatcher("/actuator/prometheus")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )
                .authorizeHttpRequests(auth ->
                        auth.anyRequest().authenticated()
                )
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    @Bean
    public PasswordEncoder monitoringPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService monitoringUserDetailsService(
            @Value("${EDUPAY_MONITORING_USERNAME:prometheus}") String username,
            @Value("${EDUPAY_MONITORING_PASSWORD:}") String password,
            PasswordEncoder encoder
    ) {

        boolean configured = password != null && !password.isBlank();

        String effectiveUsername = configured
                ? username
                : "__monitoring_disabled__";

        String effectivePassword = configured
                ? password
                : UUID.randomUUID().toString();

        UserDetails monitoringUser = User
                .withUsername(effectiveUsername)
                .password(encoder.encode(effectivePassword))
                .roles("MONITORING")
                .build();

        return new InMemoryUserDetailsManager(monitoringUser);
    }
}