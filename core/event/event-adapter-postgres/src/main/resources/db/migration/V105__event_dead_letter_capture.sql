-- Preserve the original broker record independently from replay lease state.
-- The source coordinate is globally identified by a configured cluster ID and
-- the original Kafka topic/partition/offset; tenant is an enforced ownership key.
CREATE TABLE IF NOT EXISTS numou_event_dead_letter_capture (
    dead_letter_record_id VARCHAR(500) PRIMARY KEY,
    cluster_id VARCHAR(200) NOT NULL,
    source_topic VARCHAR(249) NOT NULL,
    source_partition INTEGER NOT NULL CHECK (source_partition >= 0),
    source_offset BIGINT NOT NULL CHECK (source_offset >= 0),
    tenant_id UUID NOT NULL,
    event_type VARCHAR(200) NOT NULL,
    payload TEXT NOT NULL,
    payload_sha256 CHAR(64) NOT NULL,
    failure_reason VARCHAR(1000) NOT NULL,
    failure_cause VARCHAR(1000),
    captured_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_numou_event_dead_letter_source
        UNIQUE (cluster_id, source_topic, source_partition, source_offset)
);
CREATE INDEX IF NOT EXISTS ix_numou_event_dead_letter_capture_tenant_time
    ON numou_event_dead_letter_capture (tenant_id, captured_at DESC);
COMMENT ON TABLE numou_event_dead_letter_capture IS
    'Trusted immutable snapshot of original Kafka dead-letter records; replay lease and audit state are stored separately.';

CREATE OR REPLACE FUNCTION numou_event_dead_letter_capture_immutable()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'numou_event_dead_letter_capture is immutable';
END;
$$;
CREATE TRIGGER trg_numou_event_dead_letter_capture_no_update_delete
    BEFORE UPDATE OR DELETE ON numou_event_dead_letter_capture
    FOR EACH ROW EXECUTE FUNCTION numou_event_dead_letter_capture_immutable();
CREATE TRIGGER trg_numou_event_dead_letter_capture_no_truncate
    BEFORE TRUNCATE ON numou_event_dead_letter_capture
    FOR EACH STATEMENT EXECUTE FUNCTION numou_event_dead_letter_capture_immutable();
