CREATE TABLE user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(32) NOT NULL,
    secret_hash VARCHAR(100) NOT NULL,
    role VARCHAR(16) NOT NULL,
    department VARCHAR(16),
    active BOOLEAN NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uk_user_username UNIQUE (username),
    CONSTRAINT ck_user_role CHECK (role IN ('WAITER', 'CASHIER', 'STATION', 'ADMIN')),
    CONSTRAINT ck_user_department CHECK (department IN ('KITCHEN', 'BAR')),
    CONSTRAINT ck_user_station CHECK ((role = 'STATION') = (department IS NOT NULL))
);

CREATE TABLE audit_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT,
    action VARCHAR(32) NOT NULL,
    details VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_audit_log_user FOREIGN KEY (user_id) REFERENCES user (id)
);
