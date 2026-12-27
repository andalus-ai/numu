package tech.kayys.numou.tenancy.adapter.memory;

import tech.kayys.numou.tenancy.domain.tenant.Tenant;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.tenancy.spi.port.TenantRepository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory TenantRepository for local/test use.
 * Stored snapshots are detached from callers so optimistic-version checks
 * behave consistently with the durable adapter.
 */
public final class InMemoryTenantRepository implements TenantRepository {

    private final Map<TenantId, Tenant> store = new ConcurrentHashMap<>();

    @Override
    public Tenant saveNew(Tenant tenant) {
        Tenant snapshot = snapshot(tenant);
        Tenant previous = store.putIfAbsent(tenant.id(), snapshot);
        if (previous != null) {
            throw new IllegalStateException("Tenant already exists: " + tenant.id());
        }
        return tenant;
    }

    @Override
    public Tenant save(Tenant tenant, int expectedVersion) {
        if (expectedVersion < 0 || tenant.getVersion() <= expectedVersion) {
            throw new IllegalArgumentException("A persisted tenant update must advance its version");
        }
        Tenant snapshot = snapshot(tenant);
        final boolean[] updated = {false};
        store.compute(tenant.id(), (id, current) -> {
            if (current == null || current.getVersion() != expectedVersion) {
                return current;
            }
            updated[0] = true;
            return snapshot;
        });
        if (!updated[0]) {
            throw new IllegalStateException("Tenant was concurrently changed or does not exist: " + tenant.id());
        }
        return tenant;
    }

    @Override
    public Optional<Tenant> findById(TenantId tenantId) {
        return Optional.ofNullable(store.get(tenantId)).map(InMemoryTenantRepository::snapshot);
    }

    @Override
    public Optional<Tenant> findByCode(String code) {
        return store.values().stream()
                .filter(tenant -> tenant.code().equals(code))
                .findFirst()
                .map(InMemoryTenantRepository::snapshot);
    }

    @Override
    public boolean existsByCode(String code) {
        return store.values().stream().anyMatch(tenant -> tenant.code().equals(code));
    }

    private static Tenant snapshot(Tenant tenant) {
        return Tenant.reconstitute(
                tenant.id(),
                tenant.code(),
                tenant.name(),
                tenant.organization(),
                tenant.status(),
                tenant.audit(),
                tenant.getCreatedAt(),
                tenant.getUpdatedAt(),
                tenant.getVersion());
    }
}
