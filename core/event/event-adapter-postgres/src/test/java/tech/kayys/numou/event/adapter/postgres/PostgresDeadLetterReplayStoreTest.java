package tech.kayys.numou.event.adapter.postgres;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.postgresql.ds.PGSimpleDataSource;
import tech.kayys.numou.event.spi.port.DeadLetterReplayStorePort;\nimport tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;\nimport tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PostgreSQL integration tests enabled with NUMOU_TEST_POSTGRES_URL. */
class PostgresDeadLetterReplayStoreTest {
    private String schema;
    private PGSimpleDataSource root;
    private PGSimpleDataSource scoped;
    private PostgresDeadLetterReplayStore store;\n    private PostgresDeadLetterCaptureStore captureStore;
    private final UUID tenant = UUID.randomUUID();

    @BeforeEach
    void setUp() throws Exception {
        String url = System.getenv("NUMOU_TEST_POSTGRES_URL");
        Assumptions.assumeTrue(url != null && !url.isBlank(),
                "Set NUMOU_TEST_POSTGRES_URL to run PostgreSQL replay integration tests");
        root = new PGSimpleDataSource();
        root.setURL(url);
        String user = System.getenv("NUMOU_TEST_POSTGRES_USER");
        String password = System.getenv("NUMOU_TEST_POSTGRES_PASSWORD");
        if (user != null) root.setUser(user);
        if (password != null) root.setPassword(password);
        schema = "event_dlq_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = root.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
        }

        scoped = new PGSimpleDataSource();
        scoped.setURL(url);
        if (user != null) scoped.setUser(user);
        if (password != null) scoped.setPassword(password);
        scoped.setCurrentSchema(schema);
        Flyway.configure().dataSource(scoped).schemas(schema).defaultSchema(schema)
                .locations("classpath:db/migration").load().migrate();
        store = new PostgresDeadLetterReplayStore(scoped, Duration.ofMillis(150));\n        captureStore = new PostgresDeadLetterCaptureStore(scoped);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (root == null || schema == null) return;
        try (Connection connection = root.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    @Test
    void concurrentReplayRequestsHaveOnlyOneWinner() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> store.beginReplay(request("dlq-1", tenant, "a".repeat(64)))
                    .await().indefinitely());
            var second = pool.submit(() -> store.beginReplay(request("dlq-1", tenant, "a".repeat(64)))
                    .await().indefinitely());
            var resultA = first.get(10, TimeUnit.SECONDS);
            var resultB = second.get(10, TimeUnit.SECONDS);
            assertThat(java.util.List.of(resultA.status(), resultB.status()))
                    .containsExactlyInAnyOrder(DeadLetterReplayStorePort.ClaimStatus.ACQUIRED,
                            DeadLetterReplayStorePort.ClaimStatus.IN_PROGRESS);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void expiredLeaseIsReclaimedAndOldTokenIsFenced() throws Exception {
        var first = store.beginReplay(request("dlq-2", tenant, "b".repeat(64))).await().indefinitely();
        Thread.sleep(250);
        assertThatThrownBy(() -> store.completeReplay(first).await().indefinitely())
                .isInstanceOf(IllegalStateException.class);
        var second = store.beginReplay(request("dlq-2", tenant, "b".repeat(64))).await().indefinitely();
        assertThat(second.status()).isEqualTo(DeadLetterReplayStorePort.ClaimStatus.ACQUIRED);
        assertThat(second.claimToken()).isNotEqualTo(first.claimToken());
        assertThatThrownBy(() -> store.completeReplay(first).await().indefinitely())
                .isInstanceOf(IllegalStateException.class);
        store.completeReplay(second).await().indefinitely();
        var done = store.beginReplay(request("dlq-2", tenant, "b".repeat(64))).await().indefinitely();
        assertThat(done.status()).isEqualTo(DeadLetterReplayStorePort.ClaimStatus.ALREADY_COMPLETED);
    }

    @Test
    void sourceRecordCannotBeReboundToAnotherTenantOrPayload() {
        store.beginReplay(request("dlq-3", tenant, "c".repeat(64))).await().indefinitely();
        assertThatThrownBy(() -> store.beginReplay(request("dlq-3", UUID.randomUUID(), "c".repeat(64)))
                .await().indefinitely()).isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> store.beginReplay(request("dlq-3", tenant, "d".repeat(64)))
                .await().indefinitely()).isInstanceOf(SecurityException.class);
    }


    @Test
    void failedAttemptCanBeRetriedAndEveryTransitionIsAudited() throws Exception {
        var first = store.beginReplay(request("dlq-retry", tenant, "e".repeat(64))).await().indefinitely();
        assertThat(first.status()).isEqualTo(DeadLetterReplayStorePort.ClaimStatus.ACQUIRED);

        store.failReplay(first, "BrokerUnavailable").await().indefinitely();

        var retry = store.beginReplay(request("dlq-retry", tenant, "e".repeat(64))).await().indefinitely();
        assertThat(retry.status()).isEqualTo(DeadLetterReplayStorePort.ClaimStatus.ACQUIRED);
        assertThat(retry.attempt()).isEqualTo(2);
        store.completeReplay(retry).await().indefinitely();

        try (Connection connection = scoped.getConnection();
             var statement = connection.prepareStatement("""
                     SELECT action, count(*)
                       FROM numou_event_dead_letter_replay_audit
                      WHERE dead_letter_record_id = ?
                      GROUP BY action
                     """)) {
            statement.setString(1, "dlq-retry");
            try (var rows = statement.executeQuery()) {
                java.util.Map<String, Integer> actions = new java.util.HashMap<>();
                while (rows.next()) actions.put(rows.getString(1), rows.getInt(2));
                assertThat(actions).containsEntry("CLAIMED", 2)
                        .containsEntry("FAILED", 1).containsEntry("COMPLETED", 1);
            }
        }

        assertThatThrownBy(() -> store.failReplay(retry, "  ").await().indefinitely())
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void replayAuditCannotBeReassignedToAnotherTenant() throws Exception {
        var claim = store.beginReplay(request("dlq-audit-tenant", tenant, "f".repeat(64)))
                .await().indefinitely();
        assertThat(claim.status()).isEqualTo(DeadLetterReplayStorePort.ClaimStatus.ACQUIRED);

        try (Connection connection = scoped.getConnection();
             var statement = connection.prepareStatement("""
                     INSERT INTO numou_event_dead_letter_replay_audit
                         (dead_letter_record_id, tenant_id, claim_token, actor_id, action,
                          detail, attempt_count, occurred_at)
                     VALUES (?, ?, ?, ?, 'CLAIMED', ?, ?, clock_timestamp())
                     """)) {
            statement.setString(1, claim.deadLetterRecordId());
            statement.setObject(2, UUID.randomUUID());
            statement.setObject(3, UUID.randomUUID());
            statement.setString(4, "operator-2");
            statement.setString(5, "cross-tenant audit attempt");
            statement.setInt(6, claim.attempt());
            assertThatThrownBy(statement::executeUpdate)
                    .isInstanceOf(java.sql.SQLException.class);
        }
    }


    @Test
    void captureIsIdempotentAndLookupIsTenantScoped() {
        CapturedDeadLetter captured = capture("capture-1", tenant, "original payload");
        assertThat(captureStore.capture(captured).await().indefinitely())
                .isEqualTo(DeadLetterCaptureStorePort.CaptureResult.INSERTED);
        assertThat(captureStore.capture(captured).await().indefinitely())
                .isEqualTo(DeadLetterCaptureStorePort.CaptureResult.ALREADY_CAPTURED);
        assertThat(captureStore.find(tenant, "capture-1").await().indefinitely())
                .contains(captured);
        assertThat(captureStore.find(UUID.randomUUID(), "capture-1").await().indefinitely())
                .isEmpty();
    }

    @Test
    void captureIdentityCannotBeReusedForDifferentTenantOrPayload() {
        captureStore.capture(capture("capture-2", tenant, "original payload")).await().indefinitely();
        assertThatThrownBy(() -> captureStore.capture(capture("capture-2", UUID.randomUUID(), "original payload"))
                .await().indefinitely()).isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> captureStore.capture(capture("capture-2", tenant, "tampered payload"))
                .await().indefinitely()).isInstanceOf(SecurityException.class);
    }


    @Test
    void capturedSourceSnapshotCannotBeMutatedOrDeleted() throws Exception {
        captureStore.capture(capture("capture-immutable", tenant, "original payload")).await().indefinitely();
        try (Connection connection = scoped.getConnection();
             var update = connection.prepareStatement("""
                     UPDATE numou_event_dead_letter_capture
                        SET payload = 'tampered'
                      WHERE dead_letter_record_id = ?
                     """)) {
            update.setString(1, "capture-immutable");
            assertThatThrownBy(update::executeUpdate).isInstanceOf(java.sql.SQLException.class);
        }
        try (Connection connection = scoped.getConnection();
             var delete = connection.prepareStatement("""
                     DELETE FROM numou_event_dead_letter_capture
                      WHERE dead_letter_record_id = ?
                     """)) {
            delete.setString(1, "capture-immutable");
            assertThatThrownBy(delete::executeUpdate).isInstanceOf(java.sql.SQLException.class);
        }
    }

    private static CapturedDeadLetter capture(String id, UUID tenant, String payload) {
        return new CapturedDeadLetter(id, "cluster-west", "orders.v1", 3, 42,
                tenant, "order.created", payload, "handler retries exhausted",
                "IllegalStateException", java.time.Instant.parse("2026-12-04T00:00:00Z"));
    }

    private static DeadLetterReplayStorePort.ReplayRequest request(String id, UUID tenant, String hash) {
        return new DeadLetterReplayStorePort.ReplayRequest(id, tenant, "operator-1",
                "controlled recovery after incident", "pos.sale.completed", hash);
    }
}
