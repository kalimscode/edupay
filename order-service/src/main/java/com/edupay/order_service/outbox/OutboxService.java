package com.edupay.order_service.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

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
            Object event
    ) {

        try {

            String json =
                    objectMapper.writeValueAsString(event);

            OutboxEvent outboxEvent =
                    new OutboxEvent(
                            aggregateType,
                            aggregateId,
                            eventType,
                            json
                    );

            repository.save(outboxEvent);

        } catch (JsonProcessingException e) {

            throw new IllegalStateException(
                    "Failed to serialize outbox event",
                    e
            );
        }
    }

    public boolean eventExists(
            String aggregateId,
            String eventType
    ) {

        return repository.existsByAggregateIdAndEventType(
                aggregateId,
                eventType
        );
    }
}