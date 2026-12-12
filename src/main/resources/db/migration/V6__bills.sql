CREATE TABLE bill (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    festival_id BIGINT NOT NULL,
    table_id BIGINT,
    counter_number INT,
    covers INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    discount_cents INT NOT NULL DEFAULT 0,
    cover_cents_snapshot INT NOT NULL,
    opened_by BIGINT NOT NULL,
    opened_at DATETIME(6) NOT NULL,
    closed_by BIGINT,
    closed_at DATETIME(6),
    version BIGINT NOT NULL DEFAULT 0,
    -- The table id while the bill is not closed, NULL otherwise: the unique key then allows
    -- one open bill per table, whatever the application does.
    open_slot BIGINT GENERATED ALWAYS AS (IF(status IN ('OPEN', 'BILL_REQUESTED'), table_id, NULL)) STORED,
    CONSTRAINT uk_bill_open_table UNIQUE (open_slot),
    CONSTRAINT ck_bill_status CHECK (status IN ('OPEN', 'BILL_REQUESTED', 'PAID', 'CANCELLED')),
    CONSTRAINT ck_bill_covers CHECK (covers >= 0),
    CONSTRAINT ck_bill_amounts CHECK (discount_cents >= 0 AND cover_cents_snapshot >= 0),
    CONSTRAINT fk_bill_festival FOREIGN KEY (festival_id) REFERENCES festival (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bill_table FOREIGN KEY (table_id) REFERENCES dining_table (id) ON DELETE RESTRICT,
    CONSTRAINT fk_bill_opened_by FOREIGN KEY (opened_by) REFERENCES user (id),
    CONSTRAINT fk_bill_closed_by FOREIGN KEY (closed_by) REFERENCES user (id)
);
