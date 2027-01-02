package tech.kayys.numou.reliability.jdbc.postgres;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers(disabledWithoutDocker = true)
class PostgresJdbcInboxStoreTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("numou_reliability_jdbc")
            .withUsername("numou")
            .withPassword("numou");

    private final PostgresJdbcInboxStore inbox = new PostgresJdbcInboxStore();

    @BeforeEach
    void createSchema() throws Exception {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS platform_inbox");
            statement.execute("""
                    CREATE TABLE platform_inbox (
                        entry_id uuid PRIMARY KEY,
                        consumer_name text NOT NULL DEFAULT 'default',
                        event_id text NOT NULL,
                        event_type text NOT NULL,
                        received_at timestamptz NOT NULL DEFAULT clock_timestamp(),
                        handled boolean NOT NULL DEFAULT false,
                        processing_token uuid,
                        locked_until timestamptz,
                        CONSTRAINT platform_inbox_consumer_event_uq UNIQUE (consumer_name, event_id)
                    )
                    """);
        }
    }

    @Test
    void recordsOncePerConsumerAndAllowsIndependentConsumers() throws Exception {
        try (Connection connection = transaction()) {
            assertTrue(inbox.recordArrival(connection, "consumer-a", "tenant-1:event-1", "payment.updated"));
            assertFalse(inbox.recordArrival(connection, "consumer-a", "tenant-1:event-1", "payment.updated"));
            assertTrue(inbox.recordArrival(connection, "consumer-b", "tenant-1:event-1", "payment.updated"));
            connection.commit();
        }
        assertEquals(2, countRows());
    }

    @Test
    void rejectsEventIdReuseWithDifferentEventType() throws Exception {
        try (Connection connection = transaction()) {
            assertTrue(inbox.recordArrival(connection, "consumer", "tenant-1:event-conflict", "payment.updated"));
            assertThrows(IllegalStateException.class,
                    () -> inbox.recordArrival(connection, "consumer", "tenant-1:event-conflict", "payment.refunded"));
            connection.rollback();
        }
        assertEquals(0, countRows());
    }

    @Test
    void claimIsTokenFencedAndCompletionRequiresLiveLease() throws Exception {
        String eventId = "tenant-1:event-claim";
        UUID firstToken = UUID.randomUUID();
        UUID secondToken = UUID.randomUUID();
        try (Connection connection = transaction()) {
            assertTrue(inbox.recordArrival(connection, "payment-outcome-v1", eventId, "payment.outcome"));
            connection.commit();
        }
        try (Connection connection = transaction()) {
            assertTrue(inbox.claim(connection, "payment-outcome-v1", eventId, firstToken, Duration.ofMinutes(1)));
            connection.commit();
        }
        try (Connection connection = transaction()) {
            assertFalse(inbox.claim(connection, "payment-outcome-v1", eventId, secondToken, Duration.ofMinutes(1)));
            assertFalse(inbox.markHandled(connection, "payment-outcome-v1", eventId, secondToken));
            assertTrue(inbox.releaseClaim(connection, "payment-outcome-v1", eventId, firstToken));
            connection.commit();
        }
        try (Connection connection = transaction()) {
            assertTrue(inbox.claim(connection, "payment-outcome-v1", eventId, secondToken, Duration.ofMinutes(1)));
            assertFalse(inbox.markHandled(connection, "payment-outcome-v1", eventId, firstToken));
            assertTrue(inbox.markHandled(connection, "payment-outcome-v1", eventId, secondToken));
            connection.commit();
        }
        try (Connection connection = transaction()) {
            assertFalse(inbox.claim(connection, "payment-outcome-v1", eventId, UUID.randomUUID(), Duration.ofMinutes(1)));
            connection.commit();
        }
    }

    @Test
    void expiredLeaseCannotBeCompletedByStaleWorker() throws Exception {
        String eventId = "tenant-1:event-expired";
        UUID staleToken = UUID.randomUUID();
        UUID currentToken = UUID.randomUUID();
        try (Connection connection = transaction()) {
            inbox.recordArrival(connection, "consumer", eventId, "sample.event");
            assertTrue(inbox.claim(connection, "consumer", eventId, staleToken, Duration.ofMillis(1)));
            connection.commit();
        }
        Thread.sleep(30);
        try (Connection connection = transaction()) {
            assertTrue(inbox.claim(connection, "consumer", eventId, currentToken, Duration.ofMinutes(1)));
            assertFalse(inbox.markHandled(connection, "consumer", eventId, staleToken));
            assertTrue(inbox.markHandled(connection, "consumer", eventId, currentToken));
            connection.commit();
        }
    }

    @Test
    void receiptAndLeaseChangesRespectCallerRollback() throws Exception {
        String eventId = "tenant-1:event-rollback";
        try (Connection connection = transaction()) {
            assertTrue(inbox.recordArrival(connection, "consumer", eventId, "sample.event"));
            connection.rollback();
        }
        try (Connection connection = transaction()) {
            assertTrue(inbox.recordArrival(connection, "consumer", eventId, "sample.event"));
            connection.commit();
        }
    }

    @Test
    void rejectsAutoCommitAndInvalidLease() throws Exception {
        try (Connection connection = connection()) {
            assertThrows(java.sql.SQLException.class,
                    () -> inbox.recordArrival(connection, "consumer", "event", "type"));
            connection.setAutoCommit(false);
            assertThrows(IllegalArgumentException.class,
                    () -> inbox.claim(connection, "consumer", "event", UUID.randomUUID(), Duration.ZERO));
        }
    }

    private Connection transaction() throws Exception {
        Connection connection = connection();
        connection.setAutoCommit(false);
        return connection;
    }

    private Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private long countRows() throws Exception {
        try (Connection connection = connection();
             PreparedStatement statement = connection.prepareStatement("SELECT count(*) FROM platform_inbox");
             var rows = statement.executeQuery()) {
            rows.next();
            return rows.getLong(1);
        }
    }
}
