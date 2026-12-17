package tech.kayys.numou.reliability.adapter.scheduler;

import io.quarkus.scheduler.Scheduled;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;
import tech.kayys.numou.reliability.spi.port.OutboxRelayPort;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Drives a relay with an explicit scope. Tenant mode is isolated by the store claim predicate;
 * global mode is reserved for an explicitly authorized platform worker.
 */
@ApplicationScoped
public class OutboxRelayScheduler {

    private static final Logger LOG = Logger.getLogger(OutboxRelayScheduler.class);
    private static final int MAX_BATCHES_PER_TICK = 20;

    @Inject
    OutboxRelayPort relay;

    @ConfigProperty(name = "numou.outbox.relay.mode", defaultValue = "disabled")
    String mode;

    @ConfigProperty(name = "numou.outbox.relay.tenant-id")
    Optional<UUID> tenantId;

    @ConfigProperty(name = "numou.outbox.relay.allow-global", defaultValue = "false")
    boolean allowGlobal;

    @Scheduled(every = "{numou.outbox.relay-interval:1s}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP,
            identity = "outbox-relay")
    Uni<Void> tick() {
        final String configuredMode = mode.trim().toLowerCase(Locale.ROOT);
        if ("disabled".equals(configuredMode)) return Uni.createFrom().voidItem();
        if ("tenant".equals(configuredMode)) {
            final UUID scope = tenantId.orElseThrow(() ->
                    new IllegalStateException("numou.outbox.relay.tenant-id is required in tenant mode"));
            return drain(0, scope).onFailure().invoke(t -> LOG.errorf(t, "tenant outbox relay tick failed"))
                    .onFailure().recoverWithNull().replaceWithVoid();
        }
        if ("global".equals(configuredMode)) {
            if (!allowGlobal) {
                return Uni.createFrom().failure(new IllegalStateException(
                        "global outbox relay requires numou.outbox.relay.allow-global=true"));
            }
            return drain(0, null).onFailure().invoke(t -> LOG.errorf(t, "global outbox relay tick failed"))
                    .onFailure().recoverWithNull().replaceWithVoid();
        }
        return Uni.createFrom().failure(new IllegalStateException(
                "Unsupported numou.outbox.relay.mode: " + mode + " (expected disabled, tenant, or global)"));
    }

    private Uni<Integer> drain(int batches, UUID tenantScope) {
        final Uni<Integer> run = tenantScope == null ? relay.runOnce() : relay.runOnce(tenantScope);
        return run.flatMap(n -> n > 0 && batches < MAX_BATCHES_PER_TICK
                ? drain(batches + 1, tenantScope) : Uni.createFrom().item(n));
    }
}
