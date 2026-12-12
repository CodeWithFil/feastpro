CREATE TABLE line_void (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_line_id BIGINT NOT NULL,
    qty INT NOT NULL,
    reason VARCHAR(200) NOT NULL,
    voided_by BIGINT NOT NULL,
    voided_at DATETIME(6) NOT NULL,
    CONSTRAINT ck_void_qty CHECK (qty >= 1),
    CONSTRAINT fk_void_line FOREIGN KEY (order_line_id) REFERENCES order_line (id) ON DELETE RESTRICT,
    CONSTRAINT fk_void_user FOREIGN KEY (voided_by) REFERENCES user (id)
);
CREATE INDEX ix_void_line ON line_void (order_line_id);

-- Counter sales get a number per festival and business day; bills of a table keep these NULL.
ALTER TABLE bill ADD COLUMN business_day DATE NULL;
ALTER TABLE bill ADD CONSTRAINT uk_bill_counter UNIQUE (festival_id, business_day, counter_number);
