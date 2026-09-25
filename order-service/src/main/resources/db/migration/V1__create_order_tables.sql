CREATE TABLE orders (
                        id BIGINT NOT NULL AUTO_INCREMENT,
                        user_id BIGINT NOT NULL,
                        status VARCHAR(30) NOT NULL,
                        total_amount DECIMAL(12, 2) NOT NULL,
                        currency VARCHAR(3) NOT NULL,
                        created_at DATETIME(6) NOT NULL,
                        updated_at DATETIME(6) NOT NULL,

                        PRIMARY KEY (id),

                        CONSTRAINT chk_order_status
                            CHECK (
                                status IN (
                                           'PENDING_PAYMENT',
                                           'PAID',
                                           'CANCELLED',
                                           'REFUNDED'
                                    )
                                ),

                        CONSTRAINT chk_order_amount
                            CHECK (total_amount >= 0)
);

CREATE TABLE order_items (
                             id BIGINT NOT NULL AUTO_INCREMENT,
                             order_id BIGINT NOT NULL,
                             course_id BIGINT NOT NULL,
                             course_title VARCHAR(150) NOT NULL,
                             unit_price DECIMAL(12, 2) NOT NULL,
                             quantity INT NOT NULL,

                             PRIMARY KEY (id),

                             CONSTRAINT fk_order_item_order
                                 FOREIGN KEY (order_id)
                                     REFERENCES orders(id)
                                     ON DELETE CASCADE,

                             CONSTRAINT chk_order_item_price
                                 CHECK (unit_price >= 0),

                             CONSTRAINT chk_order_item_quantity
                                 CHECK (quantity > 0)
);

CREATE INDEX idx_orders_user_id
    ON orders(user_id);

CREATE INDEX idx_orders_status
    ON orders(status);

CREATE INDEX idx_order_items_course_id
    ON order_items(course_id);