package com.edupay.order_service.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface OutboxEventRepository
        extends JpaRepository<OutboxEvent, Long> {

    @Query("""
        SELECT e
        FROM OutboxEvent e
        WHERE e.publishedAt IS NULL
        ORDER BY e.id ASC
        """)
    List<OutboxEvent> findUnpublished();

    boolean existsByAggregateIdAndEventType(
            String aggregateId,
            String eventType
    );

    long countByPublishedAtIsNull();
}
