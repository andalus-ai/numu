-- Allow each logical consumer to process the same event independently.
-- Existing receipts remain assigned to the stable compatibility consumer "default".
ALTER TABLE platform_inbox
    ADD COLUMN IF NOT EXISTS consumer_name text NOT NULL DEFAULT 'default';

ALTER TABLE platform_inbox
    DROP CONSTRAINT IF EXISTS platform_inbox_event_uq;

CREATE UNIQUE INDEX IF NOT EXISTS platform_inbox_consumer_event_uq
    ON platform_inbox (consumer_name, event_id);

CREATE INDEX IF NOT EXISTS platform_inbox_unhandled_consumer_idx
    ON platform_inbox (consumer_name, received_at)
    WHERE handled = false;

-- A durable cursor is maintained independently for every tenant, consumer and aggregate stream.
-- The revision is a monotonic compare-and-set cursor, not a claim that every revision emits an event.
CREATE TABLE IF NOT EXISTS platform_inbox_aggregate_cursor (
    tenant_id          uuid        NOT NULL,
    consumer_name      text        NOT NULL,
    aggregate_type     text        NOT NULL,
    aggregate_id       text        NOT NULL,
    aggregate_revision bigint      NOT NULL CHECK (aggregate_revision > 0),
    updated_at         timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (tenant_id, consumer_name, aggregate_type, aggregate_id)
);

COMMENT ON TABLE platform_inbox_aggregate_cursor IS
    'Tenant- and consumer-scoped monotonic aggregate revision cursors; update atomically with consumer domain effects.';
COMMENT ON COLUMN platform_inbox_aggregate_cursor.aggregate_revision IS
    'Last successfully applied aggregate revision. Contiguous sequence/gap policy is producer-specific.';
