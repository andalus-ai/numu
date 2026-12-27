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
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    private PGSimpleDataSource dataSource;
    private PostgresTenantRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        dataSource = new PGSimpleDataSource();
        dataSource.setURL(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        try (InputStream input = getClass().getResourceAsStream("/db/migration/V1__tenancy_tenant.sql");
             Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            if (input == null) {
                throw new IllegalStateException("tenant migration missing");
            }
            statement.execute("DROP TABLE IF EXISTS tenancy_tenant CASCADE");
            statement.execute(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
        repository = new PostgresTenantRepository(dataSource);
    }

    @Test
    void persistsCanonicalIdentityAndReconstitutesWithoutPendingEvents() {
        var id = TenantId.generate();
        var organization = OrganizationRef.generate();
        var tenant = Tenant.create(id, "acme", "Acme", organization,
                AuditMeta.initial("bootstrap", Instant.parse("2026-01-02T03:04:05Z")));
        repository.saveNew(tenant);

        var loaded = repository.findByCode("acme").orElseThrow();
        assertThat(loaded.id()).isEqualTo(id);
        assertThat(loaded.organization()).isEqualTo(organization);
        assertThat(loaded.status()).isEqualTo(TenantStatus.PROVISIONING);
        assertThat(loaded.audit().createdBy()).isEqualTo("bootstrap");
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getDomainEvents()).isEmpty();
        assertThat(repository.findById(id).orElseThrow().id()).isEqualTo(id);
        assertThat(repository.existsByCode("acme")).isTrue();
    }

    @Test
    void insertsAggregateEvenWhenItWasMutatedBeforeFirstPersistence() {
        var tenant = Tenant.create(TenantId.generate(), "pre-mutated", "Before", null,
                AuditMeta.initial("operator", Instant.now()));
        tenant.rename("After");

        repository.saveNew(tenant);

        var loaded = repository.findById(tenant.id()).orElseThrow();
        assertThat(loaded.name()).isEqualTo("After");
        assertThat(loaded.getVersion()).isEqualTo(1);
    }

    @Test
    void persistsMultipleLifecycleChangesAgainstTheLoadedVersion() {
        var tenant = Tenant.create(TenantId.generate(), "lifecycle", "Lifecycle", null,
                AuditMeta.initial("operator", Instant.now()));
        repository.saveNew(tenant);

        var first = repository.findById(tenant.id()).orElseThrow();
        var stale = repository.findById(tenant.id()).orElseThrow();
        int expectedVersion = first.getVersion();

        first.activate();
        first.rename("Lifecycle renamed");
        repository.save(first, expectedVersion);

        var persisted = repository.findById(tenant.id()).orElseThrow();
        assertThat(persisted.status()).isEqualTo(TenantStatus.ACTIVE);
        assertThat(persisted.name()).isEqualTo("Lifecycle renamed");
        assertThat(persisted.getVersion()).isEqualTo(2);

        stale.rename("Stale write");
        assertThatThrownBy(() -> repository.save(stale, 0))
                .isInstanceOf(OptimisticTenantLockException.class);
    }

    @Test
    void tenantCodeIsUniqueAtDatabaseBoundary() {
        repository.saveNew(Tenant.create(TenantId.generate(), "unique", "One", null,
                AuditMeta.initial("operator", Instant.now())));

        assertThatThrownBy(() -> repository.saveNew(Tenant.create(
                TenantId.generate(), "unique", "Two", null,
                AuditMeta.initial("operator", Instant.now()))))
                .isInstanceOf(TenantPersistenceException.class);
    }
}
