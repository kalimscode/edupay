package com.edupay.api_gateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.MapReactiveUserDetailsService;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.util.matcher.PathPatternParserServerWebExchangeMatcher;

import java.util.UUID;

@Configuration
@EnableWebFluxSecurity
public class MonitoringSecurityConfig {

    @Bean
    @Order(0)
    public SecurityWebFilterChain monitoringSecurityWebFilterChain(
            ServerHttpSecurity http
    ) {

        return http
                .securityMatcher(
                        new PathPatternParserServerWebExchangeMatcher(
                                "/actuator/prometheus"
                        )
                )
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .securityContextRepository(
                        NoOpServerSecurityContextRepository.getInstance()
                )
                .authorizeExchange(exchange ->
                        exchange.anyExchange().authenticated()
                )
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    @Bean
    public PasswordEncoder monitoringPasswordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public MapReactiveUserDetailsService monitoringUserDetailsService(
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

        return new MapReactiveUserDetailsService(monitoringUser);
    }
}