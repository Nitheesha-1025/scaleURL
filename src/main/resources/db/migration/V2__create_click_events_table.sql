CREATE TABLE click_events (
    id BIGSERIAL PRIMARY KEY,
    event_id UUID NOT NULL,
    short_code VARCHAR(6) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    user_agent VARCHAR(512),
    referrer VARCHAR(2048),
    client_address VARCHAR(64),
    CONSTRAINT uk_click_events_event_id UNIQUE (event_id)
);
