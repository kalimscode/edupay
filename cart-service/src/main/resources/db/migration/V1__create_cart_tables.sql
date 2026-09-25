CREATE TABLE carts (
                       id BIGINT NOT NULL AUTO_INCREMENT,
                       user_id BIGINT NOT NULL,
                       created_at DATETIME(6) NOT NULL,
                       updated_at DATETIME(6) NOT NULL,

                       PRIMARY KEY (id),

                       CONSTRAINT uk_cart_user
                           UNIQUE (user_id)
);

CREATE TABLE cart_items (
                            id BIGINT NOT NULL AUTO_INCREMENT,
                            cart_id BIGINT NOT NULL,
                            course_id BIGINT NOT NULL,
                            course_title VARCHAR(150) NOT NULL,
                            unit_price DECIMAL(12, 2) NOT NULL,
                            created_at DATETIME(6) NOT NULL,

                            PRIMARY KEY (id),

                            CONSTRAINT fk_cart_item_cart
                                FOREIGN KEY (cart_id)
                                    REFERENCES carts(id)
                                    ON DELETE CASCADE,

                            CONSTRAINT uk_cart_course
                                UNIQUE (cart_id, course_id),

                            CONSTRAINT chk_cart_item_price
                                CHECK (unit_price >= 0)
);

CREATE INDEX idx_cart_user_id
    ON carts(user_id);

CREATE INDEX idx_cart_item_course_id
    ON cart_items(course_id);