CREATE TABLE festival (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    cover_cents INT NOT NULL DEFAULT 0,
    bill_header VARCHAR(200) NOT NULL DEFAULT '',
    paper_format VARCHAR(16) NOT NULL DEFAULT 'ROLL_80',
    paper_width_mm INT,
    paper_height_mm INT,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    -- 1 while the festival is active, NULL otherwise: the unique key then allows one active festival.
    active_slot TINYINT GENERATED ALWAYS AS (IF(active, 1, NULL)) STORED,
    CONSTRAINT uk_festival_active UNIQUE (active_slot),
    CONSTRAINT ck_festival_name CHECK (CHAR_LENGTH(TRIM(name)) >= 1),
    CONSTRAINT ck_festival_dates CHECK (ends_on >= starts_on),
    CONSTRAINT ck_festival_cover CHECK (cover_cents BETWEEN 0 AND 10000),
    CONSTRAINT ck_festival_paper CHECK (paper_format IN ('ROLL_58', 'ROLL_80', 'A6', 'A5', 'A4', 'CUSTOM')),
    CONSTRAINT ck_festival_custom CHECK ((paper_format = 'CUSTOM') = (paper_width_mm IS NOT NULL)),
    CONSTRAINT ck_festival_height CHECK (paper_height_mm IS NULL
        OR (paper_format = 'CUSTOM' AND paper_height_mm BETWEEN 50 AND 1000)),
    CONSTRAINT ck_festival_width CHECK (paper_width_mm IS NULL OR paper_width_mm BETWEEN 30 AND 300)
);
