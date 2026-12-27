package tech.kayys.numou.tenancy.adapter.postgres;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tech.kayys.numou.foundation.domain.audit.AuditMeta;
import tech.kayys.numou.foundation.domain.ref.OrganizationRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.tenancy.domain.tenant.Tenant;
import tech.kayys.numou.tenancy.domain.tenant.TenantStatus;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
class PostgresTenantRepositoryTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    private PGSimpleDataSource dataSource;
    private PostgresTenantRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        dataSource = new PGSimpleDataSource();
        dataSource.setURL(POSTGRES.getJdbcUrl()); dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        try (InputStream in = getClass().getResourceAsStream("/db/migration/V1__tenancy_tenant.sql");
             Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            if (in == null) throw new IllegalStateException("tenant migration missing");
            s.execute("DROP TABLE IF EXISTS tenancy_tenant CASCADE");
            s.execute(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        repository = new PostgresTenantRepository(dataSource);
    }

    @Test
    void persistsCanonicalIdentityAndReconstitutesWithoutPendingEvents() {
        var id = TenantId.generate();
        var organization = OrganizationRef.generate();
        var tenant = Tenant.create(id, "acme", "Acme", organization,
            AuditMeta.initial("bootstrap", Instant.parse("2026-01-02T03:04:05Z")));
        repository.save(tenant);
        var loaded = repository.findByCode("acme").orElseThrow();
        assertThat(loaded.id()).isEqualTo(id);
        assertThat(loaded.organization()).isEqualTo(organization);
        assertThat(loaded.status()).isEqualTo(TenantStatus.PROVISIONING);
        assertThat(loaded.audit().createdBy()).isEqualTo("bootstrap");
        assertThat(loaded.getCreatedAt()).isEqualTo(tenant.getCreatedAt());
        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getDomainEvents()).isEmpty();
        assertThat(repository.findById(id)).contains(loaded);
        assertThat(repository.existsByCode("acme")).isTrue();
    }

    @Test
    void persistsLifecycleUpdatesWithOptimisticVersionCheck() {
        var tenant = Tenant.create(TenantId.generate(), "lifecycle", "Lifecycle", null,
            AuditMeta.initial("operator", Instant.now()));
        repository.save(tenant);
        var first = repository.findById(tenant.id()).orElseThrow();
        var stale = repository.findById(tenant.id()).orElseThrow();
        first.activate(); repository.save(first);
        assertThat(repository.findById(tenant.id()).orElseThrow().status()).isEqualTo(TenantStatus.ACTIVE);
        stale.rename("Stale write");
        assertThatThrownBy(() -> repository.save(stale)).isInstanceOf(OptimisticTenantLockException.class);
    }

    @Test
    void tenantCodeIsUniqueAtDatabaseBoundary() {
        repository.save(Tenant.create(TenantId.generate(), "unique", "One", null,
            AuditMeta.initial("operator", Instant.now())));
        assertThatThrownBy(() -> repository.save(Tenant.create(TenantId.generate(), "unique", "Two", null,
            AuditMeta.initial("operator", Instant.now())))).isInstanceOf(TenantPersistenceException.class);
    }
}