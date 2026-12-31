-- Domain-neutral durable leases for cross-process coordination.
-- Rows are retained after release/expiry so fencing tokens never reset for a scope.
CREATE TABLE IF NOT EXISTS platform_scope_lease (
    scope_key varchar(512) PRIMARY KEY,
    owner_id uuid NOT NULL,
    lease_id uuid NOT NULL,
    fencing_token bigint NOT NULL CHECK (fencing_token > 0),
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT platform_scope_lease_owner_generation_unique UNIQUE (scope_key, owner_id, lease_id, fencing_token)
);

CREATE INDEX IF NOT EXISTS platform_scope_lease_expiry_idx
    ON platform_scope_lease (expires_at);

COMMENT ON TABLE platform_scope_lease IS
    'Durable cross-process scope leases. Rows must not be deleted or fencing tokens can reset.';
COMMENT ON COLUMN platform_scope_lease.scope_key IS
    'Canonical tenant-qualified scope key derived from trusted execution context; not an authorization credential.';
COMMENT ON COLUMN platform_scope_lease.fencing_token IS
    'Monotonically increasing per-scope generation; protected writes must reject stale generations atomically.';
