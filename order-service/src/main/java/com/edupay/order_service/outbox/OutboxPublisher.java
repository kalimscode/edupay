package com.edupay.order_service.outbox;

import com.edupay.order_service.config.KafkaConfig;
import com.edupay.order_service.event.OrderCreatedEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OutboxPublisher {

    private final OutboxEventRepository repository;

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private final ObjectMapper objectMapper;

    public OutboxPublisher(
            OutboxEventRepository repository,
            KafkaTemplate<String, Object> kafkaTemplate,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelay = 1000)
    public void publishEvents() {

        List<OutboxEvent> events =
                repository.findUnpublished();

        for (OutboxEvent event : events) {

            try {

                publish(event);

            } catch (Exception e) {

                System.err.println(
                        "Failed to publish outbox event "
                                + event.getId()
                                + ": "
                                + e.getMessage()
                );
            }
        }
    }

    private void publish(OutboxEvent event) {

        if ("ORDER_CREATED".equals(event.getEventType())) {

            OrderCreatedEvent orderCreatedEvent =
                    readOrderCreatedEvent(event);

            kafkaTemplate
                    .send(
                            KafkaConfig.ORDER_EVENTS,
                            event.getAggregateId(),
                            orderCreatedEvent
                    )
                    .whenComplete(
                            (result, exception) -> {

                                if (exception == null) {

                                    markPublished(
                                            event.getId()
                                    );

                                    System.out.println(
                                            "Published ORDER_CREATED event. "
                                                    + "Outbox ID: "
                                                    + event.getId()
                                    );

                                } else {

                                    System.err.println(
                                            "Kafka publish failed. "
                                                    + "Outbox ID: "
                                                    + event.getId()
                                                    + ", error: "
                                                    + exception.getMessage()
                                    );
                                }
                            }
                    );
        }
    }

    private OrderCreatedEvent readOrderCreatedEvent(
            OutboxEvent event
    ) {

        try {

            return objectMapper.readValue(
                    event.getPayload(),
                    OrderCreatedEvent.class
            );

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Failed to deserialize ORDER_CREATED event",
                    e
            );
        }
    }

    private void markPublished(Long id) {

        repository.findById(id)
                .ifPresent(event -> {

                    event.markPublished();

                    repository.save(event);
                });
    }
}