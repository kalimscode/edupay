package com.edupay.api_gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.server.WebFilter;

@Configuration
public class SecurityHeadersConfig {

    @Bean
    public WebFilter securityHeadersFilter() {

        return (exchange, chain) -> {

            exchange.getResponse()
                    .getHeaders()
                    .add("X-Content-Type-Options", "nosniff");

            exchange.getResponse()
                    .getHeaders()
                    .add("X-Frame-Options", "DENY");

            exchange.getResponse()
                    .getHeaders()
                    .add("Referrer-Policy", "no-referrer");

            return chain.filter(exchange);
        };
    }
}