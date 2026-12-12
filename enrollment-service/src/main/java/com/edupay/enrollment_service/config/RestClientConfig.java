package com.edupay.enrollment_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }

    @Bean
    public RestClient orderRestClient(
            RestClient.Builder builder,
            @org.springframework.beans.factory.annotation.Value("${edupay.order-service.url:http://localhost:8084}") String url) {
        return builder.baseUrl(url).build();
    }
}
