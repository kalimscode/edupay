package com.edupay.notification_service.consumer;

import com.edupay.notification_service.service.NotificationService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class EnrollmentCreatedEventConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(EnrollmentCreatedEventConsumer.class);

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    public EnrollmentCreatedEventConsumer(
            ObjectMapper objectMapper,
            NotificationService notificationService
    ) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
    }

    @KafkaListener(
            topics = "enrollment.events",
            groupId = "${spring.kafka.consumer.group-id}",
            containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(
            ConsumerRecord<String, String> record
    ) {

        String message = record.value();

        log.info(
                "Received enrollment event. topic={}, partition={}, offset={}",
                record.topic(),
                record.partition(),
                record.offset()
        );

        try {

            if (message == null || message.isBlank()) {

                log.warn(
                        "Ignoring empty Kafka message. topic={}, partition={}, offset={}",
                        record.topic(),
                        record.partition(),
                        record.offset()
                );

                return;
            }

            JsonNode payload =
                    objectMapper.readTree(message);

            String eventType =
                    payload.path("eventType").asText(null);

            if (!"ENROLLMENT_CREATED".equals(eventType)) {

                log.debug(
                        "Ignoring Kafka event with eventType={}",
                        eventType
                );

                return;
            }

            String eventId =
                    payload.path("eventId").asText(null);

            long enrollmentId =
                    payload.path("enrollmentId").asLong(0);

            long userId =
                    payload.path("userId").asLong(0);

            long courseId =
                    payload.path("courseId").asLong(0);

            if (eventId == null || eventId.isBlank()) {
                throw new IllegalArgumentException("Invalid eventId");
            }

            if (enrollmentId <= 0) {
                throw new IllegalArgumentException("Invalid enrollmentId");
            }

            if (userId <= 0) {
                throw new IllegalArgumentException("Invalid userId");
            }

            if (courseId <= 0) {
                throw new IllegalArgumentException("Invalid courseId");
            }

            notificationService.createEnrollmentNotification(
                    eventId,
                    enrollmentId,
                    userId,
                    courseId
            );

            log.info(
                    "Enrollment event processed successfully (notification created or already existed). eventId={}, enrollmentId={}, userId={}, courseId={}",
                    eventId,
                    enrollmentId,
                    userId,
                    courseId
            );

        } catch (Exception exception) {

            log.error(
                    "Failed to process ENROLLMENT_CREATED event. message={}",
                    message,
                    exception
            );

            throw new IllegalStateException(
                    "Failed to process ENROLLMENT_CREATED event",
                    exception
            );
        }
    }
}
