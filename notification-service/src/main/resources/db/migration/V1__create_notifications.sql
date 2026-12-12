CREATE TABLE notifications (
                               id BIGINT NOT NULL AUTO_INCREMENT,
                               user_id BIGINT NOT NULL,
                               event_id VARCHAR(100) NOT NULL,
                               type VARCHAR(50) NOT NULL,
                               title VARCHAR(200) NOT NULL,
                               message VARCHAR(1000) NOT NULL,
                               read_at DATETIME(6) NULL,
                               created_at DATETIME(6) NOT NULL,
                               PRIMARY KEY (id),

                               CONSTRAINT uk_notification_event_id
                                   UNIQUE (event_id)
);

CREATE INDEX idx_notifications_user_created
    ON notifications (user_id, created_at);

CREATE INDEX idx_notifications_user_read
    ON notifications (user_id, read_at);