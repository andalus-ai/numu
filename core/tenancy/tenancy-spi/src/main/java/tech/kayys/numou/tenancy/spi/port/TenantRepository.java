package tech.kayys.numou.tenancy.spi.port;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.tenancy.domain.tenant.Tenant;

import java.util.Optional;

/**
 * Repository port for the canonical Tenant aggregate.
 * Infrastructure implementations must enforce optimistic concurrency.
 */
public interface TenantRepository {

    /** Inserts a tenant that has not yet been persisted. */
    Tenant saveNew(Tenant tenant);

    /**
     * Persists a changed tenant only when the stored version equals
     * {@code expectedVersion}. The aggregate may have undergone multiple
     * valid transitions since it was loaded.
     */
    Tenant save(Tenant tenant, int expectedVersion);

    /**
     * Compatibility method for callers performing exactly one transition.
     * New application code should pass the version captured before mutation.
     */
    @Deprecated
    default Tenant save(Tenant tenant) {
        if (tenant.getVersion() == 0) {
            return saveNew(tenant);
        }
        return save(tenant, tenant.getVersion() - 1);
    }

    Optional<Tenant> findById(TenantId tenantId);

    Optional<Tenant> findByCode(String code);

    boolean existsByCode(String code);
}
