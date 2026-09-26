package com.edupay.payment_service.outbox;

import com.edupay.payment_service.config.KafkaConfig;
import com.edupay.payment_service.event.PaymentFailedEvent;
import com.edupay.payment_service.event.PaymentSucceededEvent;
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

        List<OutboxEvent> events = repository.findUnpublished();

        for (OutboxEvent event : events) {

            try {

                publish(event);

            } catch (Exception e) {

                System.err.println(
                        "Failed to process outbox event "
                                + event.getId()
                );

                e.printStackTrace();
            }
        }
    }

    private void publish(OutboxEvent event) {

        Object payload;

        switch (event.getEventType()) {

            case "PAYMENT_SUCCEEDED" -> payload =
                    readPaymentSucceededEvent(event);

            case "PAYMENT_FAILED" -> payload =
                    readPaymentFailedEvent(event);

            default -> {
                System.err.println(
                        "Unknown outbox event type: "
                                + event.getEventType()
                );
                return;
            }
        }

        kafkaTemplate
                .send(
                        KafkaConfig.PAYMENT_EVENTS,
                        event.getAggregateId(),
                        payload
                )
                .whenComplete((result, exception) -> {

                    if (exception == null) {

                        markPublished(event.getId());

                        System.out.println(
                                "Published payment event. Outbox ID: "
                                        + event.getId()
                        );

                    } else {

                        System.err.println(
                                "Kafka publish failed. Outbox ID: "
                                        + event.getId()
                                        + ", error: "
                                        + exception.getMessage()
                        );
                    }
                });
    }

    private PaymentSucceededEvent readPaymentSucceededEvent(
            OutboxEvent event
    ) {

        try {

            return objectMapper.readValue(
                    event.getPayload(),
                    PaymentSucceededEvent.class
            );

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Failed to deserialize PAYMENT_SUCCEEDED event",
                    e
            );
        }
    }

    private PaymentFailedEvent readPaymentFailedEvent(
            OutboxEvent event
    ) {

        try {

            return objectMapper.readValue(
                    event.getPayload(),
                    PaymentFailedEvent.class
            );

        } catch (Exception e) {

            throw new IllegalStateException(
                    "Failed to deserialize PAYMENT_FAILED event",
                    e
            );
        }
    }

    private void markPublished(Long eventId) {

        repository.findById(eventId)
                .ifPresent(event -> {

                    event.markPublished();

                    repository.save(event);
                });
    }
}