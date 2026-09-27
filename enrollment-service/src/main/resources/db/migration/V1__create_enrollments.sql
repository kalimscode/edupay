CREATE TABLE enrollments (
                             id BIGINT NOT NULL AUTO_INCREMENT,

                             user_id BIGINT NOT NULL,

                             course_id BIGINT NOT NULL,

                             order_id BIGINT NOT NULL,

                             payment_id BIGINT NOT NULL,

                             status VARCHAR(30) NOT NULL,

                             enrolled_at DATETIME(6) NOT NULL,

                             created_at DATETIME(6) NOT NULL,

                             updated_at DATETIME(6) NOT NULL,

                             PRIMARY KEY (id),

                             CONSTRAINT uk_enrollment_user_course
                                 UNIQUE (user_id, course_id),

                             CONSTRAINT uk_enrollment_order
                                 UNIQUE (order_id),

                             CONSTRAINT uk_enrollment_payment
                                 UNIQUE (payment_id),

                             INDEX idx_enrollment_user (user_id),

                             INDEX idx_enrollment_course (course_id)
);