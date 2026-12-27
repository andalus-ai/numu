package tech.kayys.numou.tenancy.adapter.postgres;

import tech.kayys.numou.foundation.domain.audit.AuditMeta;
import tech.kayys.numou.foundation.domain.ref.OrganizationRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.tenancy.domain.tenant.Tenant;
import tech.kayys.numou.tenancy.domain.tenant.TenantStatus;
import tech.kayys.numou.tenancy.spi.port.TenantRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Objects;
import java.util.Optional;

/** JDBC persistence for the canonical Tenancy tenant aggregate. */
public final class PostgresTenantRepository implements TenantRepository {
    private final DataSource dataSource;

    public PostgresTenantRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @Override
    public Tenant saveNew(Tenant tenant) {
        Objects.requireNonNull(tenant, "tenant");
        String sql = """
            INSERT INTO tenancy_tenant
              (tenant_id, code, name, organization_id, status, created_by, created_at,
               updated_by, audit_updated_at, aggregate_created_at, aggregate_updated_at, version)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bindTenant(statement, tenant);
            statement.executeUpdate();
            return tenant;
        } catch (SQLException exception) {
            throw new TenantPersistenceException("Unable to insert tenant", exception);
        }
    }

    @Override
    public Tenant save(Tenant tenant, int expectedVersion) {
        Objects.requireNonNull(tenant, "tenant");
        if (expectedVersion < 0 || tenant.getVersion() <= expectedVersion) {
            throw new IllegalArgumentException("A persisted tenant update must advance its version");
        }
        String sql = """
            UPDATE tenancy_tenant SET name = ?, organization_id = ?, status = ?, updated_by = ?,
              audit_updated_at = ?, aggregate_updated_at = ?, version = ?
            WHERE tenant_id = ? AND version = ?
            """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tenant.name());
            statement.setObject(2, tenant.organization() == null ? null : tenant.organization().value());
            statement.setString(3, tenant.status().name());
            statement.setString(4, tenant.audit().updatedBy());
            statement.setTimestamp(5, Timestamp.from(tenant.audit().updatedAt()));
            statement.setTimestamp(6, Timestamp.from(tenant.getUpdatedAt()));
            statement.setInt(7, tenant.getVersion());
            statement.setObject(8, tenant.id().value());
            statement.setInt(9, expectedVersion);
            if (statement.executeUpdate() != 1) {
                throw new OptimisticTenantLockException(
                        "Tenant was concurrently changed or does not exist: " + tenant.id());
            }
            return tenant;
        } catch (SQLException exception) {
            throw new TenantPersistenceException("Unable to update tenant", exception);
        }
    }

    private static void bindTenant(PreparedStatement statement, Tenant tenant) throws SQLException {
        statement.setObject(1, tenant.id().value());
        statement.setString(2, tenant.code());
        statement.setString(3, tenant.name());
        statement.setObject(4, tenant.organization() == null ? null : tenant.organization().value());
        statement.setString(5, tenant.status().name());
        statement.setString(6, tenant.audit().createdBy());
        statement.setTimestamp(7, Timestamp.from(tenant.audit().createdAt()));
        statement.setString(8, tenant.audit().updatedBy());
        statement.setTimestamp(9, Timestamp.from(tenant.audit().updatedAt()));
        statement.setTimestamp(10, Timestamp.from(tenant.getCreatedAt()));
        statement.setTimestamp(11, Timestamp.from(tenant.getUpdatedAt()));
        statement.setInt(12, tenant.getVersion());
    }

    @Override
    public Optional<Tenant> findById(TenantId id) {
        Objects.requireNonNull(id, "tenantId");
        return query("tenant_id = ?", statement -> statement.setObject(1, id.value()));
    }

    @Override
    public Optional<Tenant> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return query("code = ?", statement -> statement.setString(1, code));
    }

    @Override
    public boolean existsByCode(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT 1 FROM tenancy_tenant WHERE code = ?")) {
            statement.setString(1, code);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException exception) {
            throw new TenantPersistenceException("Unable to check tenant code", exception);
        }
    }

    private Optional<Tenant> query(String predicate, Binder binder) {
        String sql = """
            SELECT tenant_id, code, name, organization_id, status, created_by, created_at,
              updated_by, audit_updated_at, aggregate_created_at, aggregate_updated_at, version
            FROM tenancy_tenant WHERE
            """ + predicate;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(map(result)) : Optional.empty();
            }
        } catch (SQLException exception) {
            throw new TenantPersistenceException("Unable to load tenant", exception);
        }
    }

    private static Tenant map(ResultSet result) throws SQLException {
        var organization = result.getObject("organization_id", java.util.UUID.class);
        var audit = new AuditMeta(
                result.getString("created_by"),
                result.getTimestamp("created_at").toInstant(),
                result.getString("updated_by"),
                result.getTimestamp("audit_updated_at").toInstant());
        return Tenant.reconstitute(
                TenantId.of(result.getObject("tenant_id", java.util.UUID.class)),
                result.getString("code"),
                result.getString("name"),
                organization == null ? null : OrganizationRef.of(organization),
                TenantStatus.valueOf(result.getString("status")),
                audit,
                result.getTimestamp("aggregate_created_at").toInstant(),
                result.getTimestamp("aggregate_updated_at").toInstant(),
                result.getInt("version"));
    }

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement statement) throws SQLException;
    }
}
