package com.edupay.order_service.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KafkaConfig {

    public static final String ORDER_EVENTS = "order.events";

    @Bean
    public NewTopic orderEventsTopic() {

        return new NewTopic(
                ORDER_EVENTS,
                3,
                (short) 1
        );
    }
}

