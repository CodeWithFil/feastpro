CREATE TABLE customer_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    bill_id BIGINT NOT NULL,
    client_uuid CHAR(36) NOT NULL,
    waiter_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_order_client_uuid UNIQUE (client_uuid),
    CONSTRAINT fk_order_bill FOREIGN KEY (bill_id) REFERENCES bill (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_waiter FOREIGN KEY (waiter_id) REFERENCES user (id)
);

CREATE TABLE department_ticket (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id BIGINT NOT NULL,
    department VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    delivered_at DATETIME(6),
    delivered_by BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_ticket_department CHECK (department IN ('KITCHEN', 'BAR')),
    CONSTRAINT ck_ticket_status CHECK (status IN ('PENDING', 'DELIVERED')),
    CONSTRAINT fk_ticket_order FOREIGN KEY (order_id) REFERENCES customer_order (id) ON DELETE RESTRICT,
    CONSTRAINT fk_ticket_delivered_by FOREIGN KEY (delivered_by) REFERENCES user (id)
);
CREATE INDEX ix_ticket_queue ON department_ticket (department, status, created_at, id);

CREATE TABLE order_line (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    name_snapshot VARCHAR(80) NOT NULL,
    price_cents_snapshot INT NOT NULL,
    qty INT NOT NULL,
    note VARCHAR(200),
    CONSTRAINT ck_line_qty CHECK (qty BETWEEN 1 AND 99),
    CONSTRAINT ck_line_price CHECK (price_cents_snapshot >= 0),
    CONSTRAINT fk_line_ticket FOREIGN KEY (ticket_id) REFERENCES department_ticket (id) ON DELETE RESTRICT,
    CONSTRAINT fk_line_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE RESTRICT
);
