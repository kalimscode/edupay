package com.edupay.payment_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Public mock-provider webhook.
     *
     * This endpoint is intentionally outside the JWT-protected
     * security chain because the mock payment provider does not
     * have a Keycloak access token.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain webhookSecurityFilterChain(
            HttpSecurity http
    ) throws Exception {

        http
                .securityMatcher("/api/v1/payments/webhooks/**")
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/payments/webhooks/mock"
                        ).permitAll()
                        .anyRequest().denyAll()
                );

        return http.build();
    }

    /**
     * Normal payment API.
     *
     * All non-webhook payment endpoints require a valid Keycloak JWT.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain paymentSecurityFilterChain(HttpSecurity http, @org.springframework.beans.factory.annotation.Value("${edupay.payment.mock-checkout.enabled:false}") boolean mockCheckoutEnabled) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/info"
                        ).permitAll()
                        // This public checkout is only for the local mock provider. Disable
                        // EDUPAY_MOCK_CHECKOUT_ENABLED outside local development.
                        .requestMatchers(HttpMethod.GET, "/api/v1/payments/mock/**").access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(mockCheckoutEnabled))
                        .requestMatchers(HttpMethod.POST, "/api/v1/payments/mock/*/complete").access((authentication, context) -> new org.springframework.security.authorization.AuthorizationDecision(mockCheckoutEnabled))
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(
                        oauth2 -> oauth2.jwt(Customizer.withDefaults())
                );

        return http.build();
    }
}
