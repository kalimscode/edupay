CREATE TABLE outbox_events (
                               id BIGINT NOT NULL AUTO_INCREMENT,
                               aggregate_type VARCHAR(100) NOT NULL,
                               aggregate_id VARCHAR(100) NOT NULL,
                               event_type VARCHAR(100) NOT NULL,
                               payload JSON NOT NULL,
                               created_at DATETIME(6) NOT NULL,
                               published_at DATETIME(6) NULL,

                               PRIMARY KEY (id),

                               CONSTRAINT uk_enrollment_outbox_aggregate_event
                                   UNIQUE (aggregate_id, event_type)
);

CREATE INDEX idx_enrollment_outbox_unpublished
    ON outbox_events (published_at, id);

CREATE INDEX idx_enrollment_outbox_aggregate
    ON outbox_events (aggregate_type, aggregate_id);