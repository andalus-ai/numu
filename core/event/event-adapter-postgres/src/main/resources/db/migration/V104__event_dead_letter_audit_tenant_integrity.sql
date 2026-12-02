-- Strengthen tenant consistency between a replay record and its append-only audit.
-- The record identifier is globally unique, but the tenant is part of the
-- authorization boundary and must be enforced by PostgreSQL as well.
ALTER TABLE numou_event_dead_letter_replay
    ADD CONSTRAINT uq_numou_event_dead_letter_replay_identity
    UNIQUE (dead_letter_record_id, tenant_id);

ALTER TABLE numou_event_dead_letter_replay_audit
    ADD CONSTRAINT fk_numou_event_dead_letter_replay_audit_tenant
    FOREIGN KEY (dead_letter_record_id, tenant_id)
    REFERENCES numou_event_dead_letter_replay (dead_letter_record_id, tenant_id);

COMMENT ON TABLE event_dead_letter_record IS
    'Legacy Kafka-source DLQ capture schema retained for migration compatibility; active replay coordination uses numou_event_dead_letter_replay.';
