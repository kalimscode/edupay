CREATE TABLE users (
                       id BIGINT NOT NULL AUTO_INCREMENT,

                       keycloak_user_id VARCHAR(100) NOT NULL,

                       username VARCHAR(100) NOT NULL,

                       email VARCHAR(255) NOT NULL,

                       first_name VARCHAR(100),

                       last_name VARCHAR(100),

                       role VARCHAR(30) NOT NULL,

                       created_at DATETIME(6) NOT NULL,

                       updated_at DATETIME(6) NOT NULL,

                       PRIMARY KEY (id),

                       CONSTRAINT uk_user_keycloak_id
                           UNIQUE (keycloak_user_id),

                       CONSTRAINT chk_user_role
                           CHECK (
                               role IN (
                                        'STUDENT',
                                        'INSTRUCTOR',
                                        'ADMIN'
                                   )
                               )
);

CREATE INDEX idx_user_email
    ON users(email);