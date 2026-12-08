CREATE TABLE urls (
    id BIGSERIAL PRIMARY KEY,
    original_url VARCHAR(2048) NOT NULL,
    short_code VARCHAR(6) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_urls_short_code UNIQUE (short_code)
);
