package tech.kayys.numou.event.adapter.postgres;

import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.infrastructure.Infrastructure;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CaptureResult;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** PostgreSQL idempotent store for the original Kafka DLQ payload and source coordinates. */
@ApplicationScoped
public final class PostgresDeadLetterCaptureStore implements DeadLetterCaptureStorePort {
    private final DataSource dataSource;

    @Inject
    public PostgresDeadLetterCaptureStore(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource is required");
    }

    @Override
    public Uni<CaptureResult> capture(CapturedDeadLetter record) {
        Objects.requireNonNull(record, "record");
        return Uni.createFrom().item(() -> captureBlocking(record))
                .runSubscriptionOn(Infrastructure.getDefaultWorkerPool());
    }

    private CaptureResult captureBlocking(CapturedDeadLetter record) {
        String insert = """
                INSERT INTO numou_event_dead_letter_capture
                    (dead_letter_record_id, cluster_id, source_topic, source_partition, source_offset,
                     tenant_id, event_type, payload, payload_sha256, failure_reason, failure_cause, captured_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (dead_letter_record_id) DO NOTHING
                """;
        String select = """
                SELECT cluster_id, source_topic, source_partition, source_offset, tenant_id,
                       event_type, payload_sha256
                  FROM numou_event_dead_letter_capture
                 WHERE dead_letter_record_id = ?
                 FOR UPDATE
                """;
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(insert)) {
                    statement.setString(1, record.deadLetterRecordId());
                    statement.setString(2, record.clusterId());
                    statement.setString(3, record.sourceTopic());
                    statement.setInt(4, record.sourcePartition());
                    statement.setLong(5, record.sourceOffset());
                    statement.setObject(6, record.tenantId());
                    statement.setString(7, record.eventType());
                    statement.setString(8, record.payload());
                    statement.setString(9, sha256(record.payload()));
                    statement.setString(10, record.failureReason());
                    statement.setString(11, record.failureCause());
                    statement.setTimestamp(12, Timestamp.from(record.capturedAt()));
                    if (statement.executeUpdate() == 1) {
                        connection.commit();
                        return CaptureResult.INSERTED;
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(select)) {
                    statement.setString(1, record.deadLetterRecordId());
                    try (ResultSet rows = statement.executeQuery()) {
                        if (!rows.next()) throw new SQLException("DLQ capture disappeared while locking");
                        boolean identical = record.clusterId().equals(rows.getString("cluster_id"))
                                && record.sourceTopic().equals(rows.getString("source_topic"))
                                && record.sourcePartition() == rows.getInt("source_partition")
                                && record.sourceOffset() == rows.getLong("source_offset")
                                && record.tenantId().equals(rows.getObject("tenant_id", UUID.class))
                                && record.eventType().equals(rows.getString("event_type"))
                                && sha256(record.payload()).equals(rows.getString("payload_sha256").trim());
                        if (!identical) throw new SecurityException(
                                "DLQ capture identity was reused with different source, tenant or content");
                    }
                }
                connection.commit();
                return CaptureResult.ALREADY_CAPTURED;
            } catch (SQLException | RuntimeException failure) {
                connection.rollback();
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to persist PostgreSQL DLQ capture", failure);
        }
    }

    @Override
    public Uni<Optional<CapturedDeadLetter>> find(UUID tenantId, String deadLetterRecordId) {
        Objects.requireNonNull(tenantId, "tenantId");
        if (deadLetterRecordId == null || deadLetterRecordId.isBlank()) {
            throw new IllegalArgumentException("deadLetterRecordId is required");
        }
        return Uni.createFrom().item(() -> findBlocking(tenantId, deadLetterRecordId))
                .runSubscriptionOn(Infrastructure.getDefaultWorkerPool());
    }

    private Optional<CapturedDeadLetter> findBlocking(UUID tenantId, String id) {
        String sql = """
                SELECT dead_letter_record_id, cluster_id, source_topic, source_partition, source_offset,
                       tenant_id, event_type, payload, failure_reason, failure_cause, captured_at
                  FROM numou_event_dead_letter_capture
                 WHERE tenant_id = ? AND dead_letter_record_id = ?
                """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, tenantId);
            statement.setString(2, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                Timestamp captured = rows.getTimestamp("captured_at");
                return Optional.of(new CapturedDeadLetter(
                        rows.getString("dead_letter_record_id"), rows.getString("cluster_id"),
                        rows.getString("source_topic"), rows.getInt("source_partition"),
                        rows.getLong("source_offset"), rows.getObject("tenant_id", UUID.class),
                        rows.getString("event_type"), rows.getString("payload"),
                        rows.getString("failure_reason"), rows.getString("failure_cause"),
                        captured.toInstant()));
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to read PostgreSQL DLQ capture", failure);
        }
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
