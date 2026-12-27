package tech.kayys.numou.tenancy.adapter.postgres;

import tech.kayys.numou.foundation.domain.audit.AuditMeta;
import tech.kayys.numou.foundation.domain.ref.OrganizationRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.tenancy.domain.tenant.Tenant;
import tech.kayys.numou.tenancy.domain.tenant.TenantStatus;
import tech.kayys.numou.tenancy.spi.port.TenantRepository;
import javax.sql.DataSource;
import java.sql.*;
import java.util.Objects;
import java.util.Optional;

/** JDBC persistence for the canonical Tenancy tenant aggregate. */
public final class PostgresTenantRepository implements TenantRepository {
    private final DataSource dataSource;

    public PostgresTenantRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @Override
    public Tenant save(Tenant tenant) {
        Objects.requireNonNull(tenant, "tenant");
        return tenant.getVersion() == 0 ? insert(tenant) : update(tenant);
    }

    private Tenant insert(Tenant tenant) {
        String sql = """
            INSERT INTO tenancy_tenant
              (tenant_id, code, name, organization_id, status, created_by, created_at,
               updated_by, audit_updated_at, aggregate_created_at, aggregate_updated_at, version)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setObject(1, tenant.id().value());
            s.setString(2, tenant.code()); s.setString(3, tenant.name());
            s.setObject(4, tenant.organization() == null ? null : tenant.organization().value());
            s.setString(5, tenant.status().name());
            s.setString(6, tenant.audit().createdBy()); s.setTimestamp(7, Timestamp.from(tenant.audit().createdAt()));
            s.setString(8, tenant.audit().updatedBy()); s.setTimestamp(9, Timestamp.from(tenant.audit().updatedAt()));
            s.setTimestamp(10, Timestamp.from(tenant.getCreatedAt()));
            s.setTimestamp(11, Timestamp.from(tenant.getUpdatedAt())); s.setInt(12, tenant.getVersion());
            s.executeUpdate();
            return tenant;
        } catch (SQLException e) {
            throw new TenantPersistenceException("Unable to insert tenant", e);
        }
    }

    private Tenant update(Tenant tenant) {
        String sql = """
            UPDATE tenancy_tenant SET name = ?, organization_id = ?, status = ?, updated_by = ?,
              audit_updated_at = ?, aggregate_updated_at = ?, version = ?
            WHERE tenant_id = ? AND version = ?
            """;
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            s.setString(1, tenant.name());
            s.setObject(2, tenant.organization() == null ? null : tenant.organization().value());
            s.setString(3, tenant.status().name()); s.setString(4, tenant.audit().updatedBy());
            s.setTimestamp(5, Timestamp.from(tenant.audit().updatedAt()));
            s.setTimestamp(6, Timestamp.from(tenant.getUpdatedAt())); s.setInt(7, tenant.getVersion());
            s.setObject(8, tenant.id().value()); s.setInt(9, tenant.getVersion() - 1);
            if (s.executeUpdate() != 1)
                throw new OptimisticTenantLockException("Tenant was concurrently changed or does not exist: " + tenant.id());
            return tenant;
        } catch (SQLException e) {
            throw new TenantPersistenceException("Unable to update tenant", e);
        }
    }

    @Override
    public Optional<Tenant> findById(TenantId id) {
        Objects.requireNonNull(id, "tenantId");
        return query("tenant_id = ?", s -> s.setObject(1, id.value()));
    }

    @Override
    public Optional<Tenant> findByCode(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        return query("code = ?", s -> s.setString(1, code));
    }

    @Override
    public boolean existsByCode(String code) {
        if (code == null || code.isBlank()) return false;
        try (Connection c = dataSource.getConnection();
             PreparedStatement s = c.prepareStatement("SELECT 1 FROM tenancy_tenant WHERE code = ?")) {
            s.setString(1, code);
            try (ResultSet r = s.executeQuery()) { return r.next(); }
        } catch (SQLException e) {
            throw new TenantPersistenceException("Unable to check tenant code", e);
        }
    }

    private Optional<Tenant> query(String predicate, Binder binder) {
        String sql = """
            SELECT tenant_id, code, name, organization_id, status, created_by, created_at,
              updated_by, audit_updated_at, aggregate_created_at, aggregate_updated_at, version
            FROM tenancy_tenant WHERE
            """ + predicate;
        try (Connection c = dataSource.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            binder.bind(s);
            try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
        } catch (SQLException e) {
            throw new TenantPersistenceException("Unable to load tenant", e);
        }
    }

    private static Tenant map(ResultSet r) throws SQLException {
        var organization = r.getObject("organization_id", java.util.UUID.class);
        var audit = new AuditMeta(r.getString("created_by"), r.getTimestamp("created_at").toInstant(),
            r.getString("updated_by"), r.getTimestamp("audit_updated_at").toInstant());
        return Tenant.reconstitute(TenantId.of(r.getObject("tenant_id", java.util.UUID.class)),
            r.getString("code"), r.getString("name"),
            organization == null ? null : OrganizationRef.of(organization),
            TenantStatus.valueOf(r.getString("status")), audit,
            r.getTimestamp("aggregate_created_at").toInstant(),
            r.getTimestamp("aggregate_updated_at").toInstant(), r.getInt("version"));
    }

    @FunctionalInterface private interface Binder { void bind(PreparedStatement statement) throws SQLException; }
}