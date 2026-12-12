
package com.edupay.notification_service.config;

import org.springframework.beans.factory.annotation.Value;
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
    public RestClient userServiceRestClient(
            RestClient.Builder builder,
            @Value("${services.user.base-url:http://localhost:8082}")
            String userServiceBaseUrl
    ) {
        return builder
                .baseUrl(userServiceBaseUrl)
                .build();
    }
}
