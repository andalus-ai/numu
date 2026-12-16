package tech.kayys.numou.applicationplatform.application.installation;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.runtime.ManagedWorker;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * One worker instance per tenant. Database leases coordinate replicas while a host may
 * share a bounded scheduler across many local tenant workers.
 *
 * A scheduler supplied by the host remains host-owned: stopping this worker only cancels
 * its polling task and never shuts down the shared scheduler.
 */
public final class ApplicationInstallationOutboxManagedWorker implements ManagedWorker {
    private final TenantId tenantId;
    private final String workerId;
    private final ApplicationInstallationOutboxDispatcher dispatcher;
    private final Duration interval;
    private final Duration stopTimeout;
    private final ScheduledExecutorService sharedScheduler;
    private final AtomicBoolean inFlight = new AtomicBoolean();
    private volatile ScheduledExecutorService activeScheduler;
    private volatile ScheduledFuture<?> pollTask;
    private final AtomicReference<Instant> lastStartedAt = new AtomicReference<>();
    private final AtomicReference<Instant> lastCompletedAt = new AtomicReference<>();
    private final AtomicReference<Instant> lastSucceededAt = new AtomicReference<>();
    private final AtomicReference<String> lastFailureCode = new AtomicReference<>();
    private final AtomicLong totalPolls = new AtomicLong();
    private final AtomicLong consecutiveFailures = new AtomicLong();

    /**
     * Creates a worker with a private scheduler. Hosts managing many tenants should use
     * the overload accepting a shared, bounded ScheduledExecutorService.
     */
    public ApplicationInstallationOutboxManagedWorker(TenantId tenantId, String workerId,
            ApplicationInstallationOutboxDispatcher dispatcher, Duration interval, Duration stopTimeout) {
        this(tenantId, workerId, dispatcher, interval, stopTimeout, null);
    }

    /**
     * Creates a worker using a host-owned scheduler. The scheduler must remain available
     * until all workers using it have stopped.
     */
    public ApplicationInstallationOutboxManagedWorker(TenantId tenantId, String workerId,
            ApplicationInstallationOutboxDispatcher dispatcher, Duration interval, Duration stopTimeout,
            ScheduledExecutorService sharedScheduler) {
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.workerId = required(workerId, "workerId");
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
        this.interval = positive(interval, "interval");
        this.stopTimeout = positive(stopTimeout, "stopTimeout");
        this.sharedScheduler = sharedScheduler;
    }

    @Override public String id() { return "application-installation:" + tenantId + ":" + workerId; }

    @Override public synchronized Uni<Void> start() {
        ScheduledFuture<?> current = pollTask;
        if (current != null && !current.isCancelled() && !current.isDone()) return Uni.createFrom().voidItem();

        ScheduledExecutorService scheduler;
        if (sharedScheduler != null) {
            if (sharedScheduler.isShutdown())
                return Uni.createFrom().failure(new IllegalStateException("Shared application installation scheduler is shut down"));
            scheduler = sharedScheduler;
        } else {
            scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, id());
                thread.setDaemon(true);
                return thread;
            });
        }
        activeScheduler = scheduler;
        try {
            pollTask = scheduler.scheduleWithFixedDelay(this::tick, 0, interval.toMillis(), TimeUnit.MILLISECONDS);
        } catch (RuntimeException schedulingFailure) {
            if (sharedScheduler == null) scheduler.shutdownNow();
            activeScheduler = null;
            return Uni.createFrom().failure(schedulingFailure);
        }
        return Uni.createFrom().voidItem();
    }

    private void tick() {
        if (!inFlight.compareAndSet(false, true)) return;
        lastStartedAt.set(Instant.now());
        totalPolls.incrementAndGet();
        try {
            dispatcher.dispatchOnce(tenantId, workerId).whenComplete((ignored, failure) -> completePoll(failure));
        } catch (Throwable failure) {
            completePoll(failure);
        }
    }

    private void completePoll(Throwable failure) {
        Instant completed = Instant.now();
        lastCompletedAt.set(completed);
        if (failure == null) {
            lastSucceededAt.set(completed);
            lastFailureCode.set(null);
            consecutiveFailures.set(0);
        } else {
            lastFailureCode.set("WORKER_DISPATCH_FAILURE");
            consecutiveFailures.incrementAndGet();
        }
        inFlight.set(false);
    }

    @Override public synchronized Uni<Void> stop() {
        ScheduledFuture<?> task = pollTask;
        pollTask = null;
        if (task != null) task.cancel(false);

        ScheduledExecutorService stopping = activeScheduler;
        boolean ownsScheduler = sharedScheduler == null;
        if (stopping == null) return Uni.createFrom().voidItem();
        if (ownsScheduler) stopping.shutdown();

        return Uni.createFrom().item(() -> {
            long deadline = System.nanoTime() + stopTimeout.toNanos();
            try {
                while (inFlight.get() && System.nanoTime() < deadline) Thread.sleep(20);
                if (inFlight.get()) {
                    if (ownsScheduler) stopping.shutdownNow();
                    throw new IllegalStateException("Application installation worker did not drain before stop timeout");
                }
                if (ownsScheduler) {
                    long remaining = Math.max(0, deadline - System.nanoTime());
                    if (!stopping.awaitTermination(remaining, TimeUnit.NANOSECONDS)) {
                        stopping.shutdownNow();
                        throw new IllegalStateException("Application installation worker scheduler did not terminate");
                    }
                    if (activeScheduler == stopping) activeScheduler = null;
                }
                return (Void) null;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                if (ownsScheduler) stopping.shutdownNow();
                throw new IllegalStateException("Interrupted while stopping application installation worker", interrupted);
            }
        });
    }

    public Instant lastCompletedAt() { return lastCompletedAt.get(); }

    public String lastFailureCode() { return lastFailureCode.get(); }

    /** A read-only operational snapshot; no tenant data or exception details are exposed. */
    public WorkerHealth health() {
        return new WorkerHealth(id(), tenantId.toString(), isRunning(), inFlight.get(), totalPolls.get(),
                consecutiveFailures.get(), lastStartedAt.get(), lastCompletedAt.get(),
                lastSucceededAt.get(), lastFailureCode.get());
    }

    public record WorkerHealth(String workerId, String tenantId, boolean running, boolean inFlight,
            long totalPolls, long consecutiveFailures, Instant lastStartedAt, Instant lastCompletedAt,
            Instant lastSucceededAt, String lastFailureCode) {}

    @Override public synchronized boolean isRunning() {
        ScheduledFuture<?> task = pollTask;
        ScheduledExecutorService scheduler = activeScheduler;
        return task != null && !task.isCancelled() && !task.isDone()
                && scheduler != null && !scheduler.isShutdown();
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank() || value.trim().length() > 160)
            throw new IllegalArgumentException(name + " must contain 1 to 160 characters");
        return value.trim();
    }

    private static Duration positive(Duration value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isZero() || value.isNegative() || value.toMillis() < 1)
            throw new IllegalArgumentException(name + " must be at least one millisecond");
        return value;
    }
}
