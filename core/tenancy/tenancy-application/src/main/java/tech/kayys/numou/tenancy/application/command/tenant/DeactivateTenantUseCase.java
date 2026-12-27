package tech.kayys.numou.tenancy.application.command.tenant;

import tech.kayys.numou.tenancy.domain.tenant.Tenant;
import tech.kayys.numou.tenancy.spi.port.TenantRepository;

import java.util.Objects;

public final class DeactivateTenantUseCase {

    private final TenantRepository repository;

    public DeactivateTenantUseCase(TenantRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public void execute(DeactivateTenantCommand command) {
        Tenant tenant = repository.findById(command.tenantId())
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found: " + command.tenantId()));
        int expectedVersion = tenant.getVersion();
        tenant.deactivate();
        if (tenant.getVersion() != expectedVersion) {
            repository.save(tenant, expectedVersion);
        }
    }
}
