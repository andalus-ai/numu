CREATE TABLE tenancy_tenant (
    tenant_id UUID PRIMARY KEY,
    code VARCHAR(120) NOT NULL UNIQUE,
    name VARCHAR(240) NOT NULL,
    organization_id UUID NULL,
    status VARCHAR(24) NOT NULL CHECK (status IN ('PROVISIONING', 'ACTIVE', 'SUSPENDED', 'INACTIVE')),
    created_by VARCHAR(200) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_by VARCHAR(200) NOT NULL,
    audit_updated_at TIMESTAMPTZ NOT NULL,
    aggregate_created_at TIMESTAMPTZ NOT NULL,
    aggregate_updated_at TIMESTAMPTZ NOT NULL,
    version INTEGER NOT NULL CHECK (version >= 0),
    CONSTRAINT tenancy_tenant_code_nonblank CHECK (length(trim(code)) > 0),
    CONSTRAINT tenancy_tenant_name_nonblank CHECK (length(trim(name)) > 0)
);
CREATE INDEX tenancy_tenant_status_idx ON tenancy_tenant(status);