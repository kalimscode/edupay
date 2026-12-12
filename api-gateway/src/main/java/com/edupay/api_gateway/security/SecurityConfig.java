package com.edupay.api_gateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http
    ) {

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)

                .authorizeExchange(exchange ->
                        exchange
                                .pathMatchers(
                                        "/actuator/health",
                                        "/actuator/info"
                                )
                                .permitAll()

                                // Service-to-service only: never reachable from outside
                                .pathMatchers("/api/v1/orders/internal/**")
                                .denyAll()

                                // Payment provider callback has no Keycloak token; the payment
                                // service verifies it itself (HMAC signature)
                                .pathMatchers(
                                        HttpMethod.POST,
                                        "/api/v1/payments/webhooks/**"
                                )
                                .permitAll()

                                // Public catalogue (course-service already allows these)
                                .pathMatchers(
                                        HttpMethod.GET,
                                        "/api/v1/courses/**"
                                )
                                .permitAll()

                                .anyExchange()
                                .authenticated()
                )

                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt -> {})
                )

                .build();
    }
}