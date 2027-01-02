ALTER TABLE review_engine_executions
    ALTER COLUMN message TYPE text;

ALTER TABLE reviews
    ALTER COLUMN failure_reason TYPE text;

