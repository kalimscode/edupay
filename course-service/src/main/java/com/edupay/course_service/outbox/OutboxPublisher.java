package com.edupay.course_service.outbox;

import com.edupay.course_service.config.KafkaConfig;
import com.edupay.course_service.event.CourseEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OutboxPublisher {

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, CourseEvent> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public OutboxPublisher(
            OutboxEventRepository repository,
            KafkaTemplate<String, CourseEvent> kafkaTemplate,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Scheduled(fixedDelay = 1000)
    public void publishEvents() {

        var events = repository.findUnpublished();

        for (OutboxEvent event : events) {
            try {
                CourseEvent courseEvent =
                        objectMapper.readValue(
                                event.getPayload(),
                                CourseEvent.class
                        );

                kafkaTemplate
                        .send(
                                KafkaConfig.COURSE_EVENTS,
                                event.getAggregateId(),
                                courseEvent
                        )
                        .whenComplete((result, exception) -> {

                            if (exception == null) {
                                markPublished(event.getId());
                            } else {
                                System.err.println(
                                        "Failed to publish outbox event "
                                                + event.getId()
                                );
                            }
                        });

            } catch (Exception e) {
                System.err.println(
                        "Failed to process outbox event "
                                + event.getId()
                );

                e.printStackTrace();
            }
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