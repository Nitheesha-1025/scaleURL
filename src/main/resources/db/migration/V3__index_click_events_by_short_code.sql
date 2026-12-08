CREATE INDEX idx_click_events_short_code_occurred_at
    ON click_events (short_code, occurred_at DESC);
