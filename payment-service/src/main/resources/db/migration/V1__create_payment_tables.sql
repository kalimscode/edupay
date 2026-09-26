CREATE TABLE payments (
                          id BIGINT NOT NULL AUTO_INCREMENT,

                          order_id BIGINT NOT NULL,

                          user_id BIGINT NOT NULL,

                          amount DECIMAL(12, 2) NOT NULL,

                          currency VARCHAR(3) NOT NULL,

                          status VARCHAR(30) NOT NULL,

                          provider VARCHAR(50) NOT NULL,

                          provider_payment_id VARCHAR(150) NULL,

                          idempotency_key VARCHAR(100) NOT NULL,

                          created_at DATETIME(6) NOT NULL,

                          updated_at DATETIME(6) NOT NULL,

                          PRIMARY KEY (id),

                          CONSTRAINT uk_payment_order
                              UNIQUE (order_id),

                          CONSTRAINT uk_payment_idempotency
                              UNIQUE (idempotency_key),

                          CONSTRAINT chk_payment_amount
                              CHECK (amount >= 0),

                          CONSTRAINT chk_payment_status
                              CHECK (
                                  status IN (
                                             'PENDING',
                                             'PROCESSING',
                                             'SUCCEEDED',
                                             'FAILED',
                                             'CANCELLED',
                                             'REFUNDED'
                                      )
                                  )
);

CREATE INDEX idx_payment_user_id
    ON payments(user_id);

CREATE INDEX idx_payment_status
    ON payments(status);

CREATE INDEX idx_payment_provider_payment_id
    ON payments(provider_payment_id);


CREATE TABLE payment_attempts (
                                  id BIGINT NOT NULL AUTO_INCREMENT,

                                  payment_id BIGINT NOT NULL,

                                  attempt_number INT NOT NULL,

                                  status VARCHAR(30) NOT NULL,

                                  provider_payment_id VARCHAR(150) NULL,

                                  failure_code VARCHAR(100) NULL,

                                  failure_message VARCHAR(500) NULL,

                                  created_at DATETIME(6) NOT NULL,

                                  completed_at DATETIME(6) NULL,

                                  PRIMARY KEY (id),

                                  CONSTRAINT fk_payment_attempt_payment
                                      FOREIGN KEY (payment_id)
                                          REFERENCES payments(id)
                                          ON DELETE CASCADE,

                                  CONSTRAINT uk_payment_attempt_number
                                      UNIQUE (payment_id, attempt_number),

                                  CONSTRAINT chk_attempt_status
                                      CHECK (
                                          status IN (
                                                     'PENDING',
                                                     'PROCESSING',
                                                     'SUCCEEDED',
                                                     'FAILED'
                                              )
                                          )
);

CREATE INDEX idx_payment_attempt_payment_id
    ON payment_attempts(payment_id);