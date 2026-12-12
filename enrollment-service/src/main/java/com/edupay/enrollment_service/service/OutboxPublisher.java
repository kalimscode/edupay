package com.edupay.enrollment_service.service;

import com.edupay.enrollment_service.config.KafkaProducerConfig;
import com.edupay.enrollment_service.entity.OutboxEvent;
import com.edupay.enrollment_service.repository.OutboxEventRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxPublisher {

    public static final String ENROLLMENT_EVENTS =
            "enrollment.events";

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(
            OutboxEventRepository repository,
            KafkaTemplate<String, String> kafkaTemplate
    ) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishUnpublishedEvents() {

        for (OutboxEvent event :
                repository.findUnpublished()) {

            try {

                kafkaTemplate
                        .send(
                                ENROLLMENT_EVENTS,
                                event.getAggregateId(),
                                event.getPayload()
                        )
                        .get();

                event.markPublished();

                repository.save(event);

            } catch (Exception e) {

                System.err.println(
                        "Failed to publish enrollment outbox event "
                                + event.getId()
                                + ": "
                                + e.getMessage()
                );
            }
        }
    }
}