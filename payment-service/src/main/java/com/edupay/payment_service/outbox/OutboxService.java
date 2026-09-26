package com.edupay.payment_service.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class OutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper objectMapper;

    public OutboxService(
            OutboxEventRepository repository,
            ObjectMapper objectMapper
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public void saveEvent(
            String aggregateType,
            String aggregateId,
            String eventType,
            Object payload
    ) {

        try {

            String json =
                    objectMapper.writeValueAsString(payload);

            OutboxEvent event =
                    new OutboxEvent(
                            aggregateType,
                            aggregateId,
                            eventType,
                            json,
                            LocalDateTime.now()
                    );

            repository.save(event);

        } catch (JsonProcessingException e) {

            throw new IllegalStateException(
                    "Failed to serialize outbox event",
                    e
            );
        }
    }
}