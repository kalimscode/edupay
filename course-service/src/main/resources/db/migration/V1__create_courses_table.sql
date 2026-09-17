CREATE TABLE courses (
                         id BIGINT NOT NULL AUTO_INCREMENT,

                         title VARCHAR(150) NOT NULL,

                         description VARCHAR(500) NOT NULL,

                         price DECIMAL(12, 2) NOT NULL,

                         instructor_id BIGINT NOT NULL,

                         status VARCHAR(30) NOT NULL,

                         created_at DATETIME(6) NOT NULL,

                         updated_at DATETIME(6) NOT NULL,

                         PRIMARY KEY (id),

                         CONSTRAINT chk_course_price
                             CHECK (price >= 0),

                         CONSTRAINT chk_course_status
                             CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

CREATE INDEX idx_course_instructor_id
    ON courses (instructor_id);

CREATE INDEX idx_course_status
    ON courses (status);