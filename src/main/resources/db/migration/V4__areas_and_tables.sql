CREATE TABLE area (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    festival_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    CONSTRAINT uk_area_name UNIQUE (festival_id, name),
    CONSTRAINT fk_area_festival FOREIGN KEY (festival_id) REFERENCES festival (id) ON DELETE RESTRICT
);

CREATE TABLE dining_table (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    festival_id BIGINT NOT NULL,
    area_id BIGINT NOT NULL,
    number INT NOT NULL,
    seats INT NOT NULL,
    CONSTRAINT uk_table_number UNIQUE (festival_id, number),
    CONSTRAINT ck_table_number CHECK (number BETWEEN 1 AND 9999),
    CONSTRAINT ck_table_seats CHECK (seats BETWEEN 1 AND 99),
    CONSTRAINT fk_table_festival FOREIGN KEY (festival_id) REFERENCES festival (id) ON DELETE RESTRICT,
    CONSTRAINT fk_table_area FOREIGN KEY (area_id) REFERENCES area (id) ON DELETE RESTRICT
);
