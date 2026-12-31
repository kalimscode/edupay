package com.edupay.payment_service.outbox;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class OutboxMetrics {

    public OutboxMetrics(OutboxEventRepository repository, MeterRegistry registry) {
        Gauge.builder("edupay.outbox.unpublished", repository, r -> r.countByPublishedAtIsNull())
                .description("Outbox events not yet published to Kafka")
                .register(registry);
    }
}
