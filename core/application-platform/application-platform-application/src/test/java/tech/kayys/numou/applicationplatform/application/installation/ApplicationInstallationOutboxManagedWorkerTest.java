package tech.kayys.numou.applicationplatform.application.installation;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.applicationplatform.application.installation.ApplicationInstallationOutboxStore.ClaimedEvent;
import tech.kayys.numou.applicationplatform.domain.installation.ApplicationInstallation;
import tech.kayys.numou.applicationplatform.domain.installation.ApplicationInstallationId;
import tech.kayys.numou.applicationplatform.domain.installation.ApplicationInstallationTransition;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationInstallationOutboxManagedWorkerTest {
    @Test
    void startsPollsAndStopsGracefully() throws Exception {
        var polls = new AtomicInteger();
        ApplicationInstallationOutboxStore outbox = emptyOutbox(polls);
        var dispatcher = dispatcher(outbox);
        var worker = new ApplicationInstallationOutboxManagedWorker(TenantId.generate(), "worker-1",
                dispatcher, Duration.ofMillis(10), Duration.ofSeconds(2));

        worker.start().await().indefinitely();
        Thread.sleep(80);
        worker.stop().await().indefinitely();

        assertThat(worker.isRunning()).isFalse();
        assertThat(polls.get()).isGreaterThan(0);
        assertThat(worker.lastCompletedAt()).isNotNull();
        assertThat(worker.lastFailureCode()).isNull();
        var health = worker.health();
        assertThat(health.workerId()).isEqualTo(worker.id());
        assertThat(health.tenantId()).isNotBlank();
        assertThat(health.running()).isFalse();
        assertThat(health.inFlight()).isFalse();
        assertThat(health.totalPolls()).isGreaterThan(0);
        assertThat(health.consecutiveFailures()).isZero();
        assertThat(health.lastStartedAt()).isNotNull();
        assertThat(health.lastSucceededAt()).isNotNull();
    }

    @Test
    void reportsConsecutiveDispatchFailuresAndClearsThemAfterSuccessfulPoll() throws Exception {
        var polls = new AtomicInteger();
        var worker = new ApplicationInstallationOutboxManagedWorker(TenantId.generate(), "worker-failure-test",
                dispatcher(emptyOutbox(polls, true)), Duration.ofMillis(250), Duration.ofSeconds(2));

        worker.start().await().indefinitely();
        long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
        while (worker.health().consecutiveFailures() == 0 && System.nanoTime() < deadline) Thread.sleep(10);
        boolean failureObserved = worker.health().consecutiveFailures() > 0;
        while (worker.health().lastSucceededAt() == null && System.nanoTime() < deadline) Thread.sleep(10);
        worker.stop().await().indefinitely();

        var health = worker.health();
        assertThat(failureObserved).isTrue();
        assertThat(health.totalPolls()).isGreaterThanOrEqualTo(2);
        assertThat(health.lastCompletedAt()).isNotNull();
        assertThat(health.lastSucceededAt()).isNotNull();
        assertThat(health.consecutiveFailures()).isZero();
        assertThat(health.lastFailureCode()).isNull();
    }

    @Test
    void workersCanShareHostSchedulerAndStopIndependently() throws Exception {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
        var firstPolls = new AtomicInteger();
        var secondPolls = new AtomicInteger();
        var first = new ApplicationInstallationOutboxManagedWorker(TenantId.generate(), "shared-worker-1",
                dispatcher(emptyOutbox(firstPolls)), Duration.ofMillis(10), Duration.ofSeconds(2), scheduler);
        var second = new ApplicationInstallationOutboxManagedWorker(TenantId.generate(), "shared-worker-2",
                dispatcher(emptyOutbox(secondPolls)), Duration.ofMillis(10), Duration.ofSeconds(2), scheduler);
        try {
            first.start().await().indefinitely();
            second.start().await().indefinitely();

            long deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while ((firstPolls.get() == 0 || secondPolls.get() == 0) && System.nanoTime() < deadline)
                Thread.sleep(10);
            assertThat(firstPolls.get()).isGreaterThan(0);
            assertThat(secondPolls.get()).isGreaterThan(0);

            first.stop().await().indefinitely();
            assertThat(scheduler.isShutdown()).isFalse();
            int secondPollsAtFirstStop = secondPolls.get();
            long secondDeadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
            while (secondPolls.get() <= secondPollsAtFirstStop && System.nanoTime() < secondDeadline)
                Thread.sleep(10);

            assertThat(secondPolls.get()).isGreaterThan(secondPollsAtFirstStop);
            assertThat(first.isRunning()).isFalse();
            assertThat(second.isRunning()).isTrue();
        } finally {
            first.stop().await().indefinitely();
            second.stop().await().indefinitely();
            scheduler.shutdownNow();
        }
    }

    @Test
    void validatesWorkerIdentityAndIntervals() {
        var dispatcher = dispatcher(emptyOutbox(new AtomicInteger()));
        assertThatThrownBy(() -> new ApplicationInstallationOutboxManagedWorker(
                TenantId.generate(), " ", dispatcher, Duration.ofSeconds(1), Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ApplicationInstallationOutboxManagedWorker(
                TenantId.generate(), "worker", dispatcher, Duration.ZERO, Duration.ofSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static ApplicationInstallationOutboxDispatcher dispatcher(ApplicationInstallationOutboxStore outbox) {
        ApplicationInstallationTransitionStore installations = new ApplicationInstallationTransitionStore() {
            @Override public java.util.concurrent.CompletionStage<Optional<ApplicationInstallation>> find(
                    TenantId tenantId, ApplicationInstallationId id) {
                return CompletableFuture.completedFuture(Optional.empty());
            }
            @Override public java.util.concurrent.CompletionStage<Boolean> appendTransition(
                    ApplicationInstallation installation, ApplicationInstallationTransition transition,
                    long expectedRevision) {
                return CompletableFuture.completedFuture(false);
            }
            @Override public java.util.concurrent.CompletionStage<Boolean> appendTransitionFenced(
                    ApplicationInstallation installation, ApplicationInstallationTransition transition,
                    long expectedRevision, UUID eventId, String workerId, UUID leaseToken, Instant now) {
                return CompletableFuture.completedFuture(false);
            }
        };
        return new ApplicationInstallationOutboxDispatcher(outbox, installations,
                (app, version) -> CompletableFuture.completedFuture(Optional.empty()),
                (tenant, pkg) -> CompletableFuture.completedFuture(null),
                command -> CompletableFuture.completedFuture(null),
                java.time.Clock.systemUTC(), Duration.ofSeconds(20), Duration.ofSeconds(1),
                Duration.ofSeconds(10), 10, 3);
    }

    private static ApplicationInstallationOutboxStore emptyOutbox(AtomicInteger polls) {
        return emptyOutbox(polls, false);
    }

    private static ApplicationInstallationOutboxStore emptyOutbox(AtomicInteger polls, boolean failFirstPoll) {
        return new ApplicationInstallationOutboxStore() {
            @Override public java.util.concurrent.CompletionStage<List<ClaimedEvent>> claimDue(
                    TenantId tenantId, String workerId, Instant now, Duration lease, int limit) {
                int attempt = polls.incrementAndGet();
                if (failFirstPoll && attempt == 1)
                    return CompletableFuture.failedFuture(new IllegalStateException("simulated database outage"));
                return CompletableFuture.completedFuture(List.of());
            }
            @Override public java.util.concurrent.CompletionStage<Boolean> isLeaseActive(
                    TenantId tenantId, UUID eventId, String workerId, UUID leaseToken, Instant now) {
                return CompletableFuture.completedFuture(false);
            }
            @Override public java.util.concurrent.CompletionStage<Boolean> renewLease(
                    TenantId tenantId, UUID eventId, String workerId, UUID leaseToken, Instant now, Duration lease) {
                return CompletableFuture.completedFuture(false);
            }
            @Override public java.util.concurrent.CompletionStage<Boolean> markDelivered(
                    TenantId tenantId, UUID eventId, String workerId, UUID leaseToken, Instant now) {
                return CompletableFuture.completedFuture(false);
            }
            @Override public java.util.concurrent.CompletionStage<RetryOutcome> retry(TenantId tenantId,
                    UUID eventId, String workerId, UUID leaseToken, String failureCode,
                    Instant retryAt, Instant now, int maxAttempts) {
                return CompletableFuture.completedFuture(RetryOutcome.LEASE_LOST);
            }
        };
    }
}
