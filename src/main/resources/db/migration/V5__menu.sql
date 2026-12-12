CREATE TABLE category (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    festival_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    sort_order INT NOT NULL,
    CONSTRAINT uk_category_name UNIQUE (festival_id, name),
    CONSTRAINT fk_category_festival FOREIGN KEY (festival_id) REFERENCES festival (id) ON DELETE RESTRICT
);

CREATE TABLE product (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    price_cents INT NOT NULL,
    department VARCHAR(16) NOT NULL,
    available BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL,
    CONSTRAINT uk_product_name UNIQUE (category_id, name),
    CONSTRAINT ck_product_price CHECK (price_cents BETWEEN 0 AND 100000),
    CONSTRAINT ck_product_department CHECK (department IN ('KITCHEN', 'BAR')),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id) ON DELETE RESTRICT
);

CREATE TABLE product_allergen (
    product_id BIGINT NOT NULL,
    allergen VARCHAR(16) NOT NULL,
    PRIMARY KEY (product_id, allergen),
    CONSTRAINT fk_product_allergen FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE
);
