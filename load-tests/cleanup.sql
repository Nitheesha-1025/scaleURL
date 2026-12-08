-- Run these statements yourself when a load test is finished.
-- They remove only rows this suite creates. They do not touch other URLs or clicks.

DELETE FROM click_events
WHERE user_agent = 'k6-scaleurl';

DELETE FROM urls
WHERE original_url LIKE 'https://example.com/load-test/%';
