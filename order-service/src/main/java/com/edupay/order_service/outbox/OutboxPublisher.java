package com.edupay.order_service.outbox;

import com.edupay.order_service.config.KafkaConfig;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(
            OutboxEventRepository repository,
            KafkaTemplate<String, String> kafkaTemplate
    ) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelay = 1000)
    public void publishEvents() {

        List<OutboxEvent> events =
                repository.findUnpublished();

        for (OutboxEvent event : events) {

            try {

                if (!"ORDER_CREATED".equals(event.getEventType())
                        && !"ORDER_PAID".equals(event.getEventType())) {
                    continue;
                }

                kafkaTemplate
                        .send(
                                KafkaConfig.ORDER_EVENTS,
                                event.getAggregateId(),
                                event.getPayload()
                        )
                        .get();

                event.markPublished();

                repository.save(event);

                System.out.println(
                        "Published "
                                + event.getEventType()
                                + " event. Outbox ID: "
                                + event.getId()
                );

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
}