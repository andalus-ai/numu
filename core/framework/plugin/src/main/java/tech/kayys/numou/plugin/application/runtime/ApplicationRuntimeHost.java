package tech.kayys.numou.plugin.application.runtime;

import tech.kayys.numou.observability.HealthCheckRegistry;
import tech.kayys.numou.plugin.api.NumouPlugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Owns application runtime sessions within one host process.
 *
 * <p>Application IDs are unique within a host. Startup is serialized so two callers cannot
 * reserve or start the same application concurrently. Shutdown proceeds in reverse successful
 * startup order. Sessions whose shutdown fails remain registered and can be retried.</p>
 */
public final class ApplicationRuntimeHost implements AutoCloseable {

    private final ApplicationRuntimeCoordinator coordinator;
    private final HealthCheckRegistry healthChecks;
    private final Map<String, ApplicationRuntimeSession> sessions = new LinkedHashMap<>();
    private boolean shutdownRequested;

    public ApplicationRuntimeHost(ApplicationRuntimeCoordinator coordinator,
            HealthCheckRegistry healthChecks) {
        this.coordinator = Objects.requireNonNull(coordinator, "Runtime coordinator is required");
        this.healthChecks = Objects.requireNonNull(healthChecks, "Health check registry is required");
    }

    /**
     * Compose and start one application, then publish its readiness check to the host registry.
     * A health-registration failure rolls the just-started session back before returning failure.
     */
    public synchronized ApplicationRuntimeSession start(ApplicationComposition composition,
            Map<String, ? extends NumouPlugin> implementations,
            ApplicationPluginContextFactory contextFactory,
            ApplicationRuntimeLifecycleObserver observer) {
        Objects.requireNonNull(composition, "Application composition is required");
        String applicationId = composition.applicationId();
        if (shutdownRequested) {
            throw new IllegalStateException("Host shutdown has been requested; cannot start " + applicationId);
        }
        if (sessions.containsKey(applicationId)) {
            throw new IllegalArgumentException("Application is already running or awaiting shutdown: "
                    + applicationId);
        }

        ApplicationRuntimeSession session =
                coordinator.start(composition, implementations, contextFactory, observer);
        sessions.put(applicationId, session);
        ApplicationRuntimeHealthCheck healthCheck = new ApplicationRuntimeHealthCheck(session);
        try {
            healthChecks.register(healthCheck);
        } catch (RuntimeException registrationFailure) {
            try {
                session.stop();
                sessions.remove(applicationId);
            } catch (RuntimeException rollbackFailure) {
                // Retain ownership so close()/stop() can retry incomplete cleanup.
                registrationFailure.addSuppressed(rollbackFailure);
            }
            throw new IllegalStateException("Unable to register readiness check for application "
                    + applicationId, registrationFailure);
        }
        return session;
    }

    /** Convenience overload using an isolated default context factory and no-op observer. */
    public synchronized ApplicationRuntimeSession start(ApplicationComposition composition,
            Map<String, ? extends NumouPlugin> implementations) {
        return start(composition, implementations, new DefaultApplicationPluginContextFactory(),
                ApplicationRuntimeLifecycleObserver.NOOP);
    }

    public synchronized ApplicationRuntimeSession find(String applicationId) {
        return sessions.get(applicationId);
    }

    public synchronized List<String> applicationIds() {
        return List.copyOf(sessions.keySet());
    }

    public synchronized int size() {
        return sessions.size();
    }

    /**
     * Stops one application. Failed stops remain owned by the host and can be retried.
     */
    public synchronized void stop(String applicationId) {
        ApplicationRuntimeSession session = sessions.get(applicationId);
        if (session == null) {
            return;
        }
        session.stop();
        healthChecks.unregister(new ApplicationRuntimeHealthCheck(session).id());
        sessions.remove(applicationId);
    }

    /**
     * Stops all applications in reverse startup order. All sessions are attempted even when one
     * fails; failed sessions remain registered for a subsequent close() retry.
     */
    @Override
    public synchronized void close() {
        shutdownRequested = true;
        List<String> reverseOrder = new ArrayList<>(sessions.keySet());
        java.util.Collections.reverse(reverseOrder);
        List<RuntimeException> failures = new ArrayList<>();
        for (String applicationId : reverseOrder) {
            try {
                stop(applicationId);
            } catch (RuntimeException failure) {
                failures.add(failure);
            }
        }
        if (!failures.isEmpty()) {
            IllegalStateException aggregate = new IllegalStateException(
                    "Failed to stop " + failures.size() + " application runtime(s); "
                            + sessions.size() + " remain registered");
            failures.forEach(aggregate::addSuppressed);
            throw aggregate;
        }
    }
}
