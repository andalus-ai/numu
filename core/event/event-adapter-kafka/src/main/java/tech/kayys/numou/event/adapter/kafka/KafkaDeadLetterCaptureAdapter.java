package tech.kayys.numou.event.adapter.kafka;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Explicit adapter for records read from a configured Kafka dead-letter topic.
 * It is deliberately not an @Incoming channel: hosts opt in and control their
 * DLQ subscription, offset policy and transactional boundary.
 */
@ApplicationScoped
public final class KafkaDeadLetterCaptureAdapter {
    private final DeadLetterCaptureStorePort store;
    private final String clusterId;

    @Inject
    public KafkaDeadLetterCaptureAdapter(
            DeadLetterCaptureStorePort store,
            @ConfigProperty(name = "numou.events.kafka.cluster-id") String clusterId) {
        this.store = Objects.requireNonNull(store, "capture store is required");
        if (clusterId == null || clusterId.isBlank() || clusterId.length() > 200) {
            throw new IllegalArgumentException("numou.events.kafka.cluster-id must be configured");
        }
        this.clusterId = clusterId.trim();
    }

    /** Captures a broker-provided DLQ record; tenant metadata must survive from the original event. */
    public io.smallrye.mutiny.Uni<DeadLetterCaptureStorePort.CaptureResult> capture(
            ConsumerRecord<String, String> record) {
        Objects.requireNonNull(record, "record");
        String originalTopic = requiredHeader(record, "dead-letter-topic");
        int originalPartition = parseNonNegative(requiredHeader(record, "dead-letter-partition"),
                "dead-letter-partition");
        long originalOffset = parseNonNegativeLong(requiredHeader(record, "dead-letter-offset"),
                "dead-letter-offset");
        UUID tenantId;
        try {
            tenantId = UUID.fromString(requiredHeader(record, "numou-tenant-id"));
        } catch (IllegalArgumentException invalidTenant) {
            throw new SecurityException("DLQ record has no valid trusted tenant header", invalidTenant);
        }
        String eventType = requiredHeader(record, "numou-event-type");
        if (!eventType.matches("[A-Za-z0-9._-]+") || eventType.equals(".") || eventType.equals("..")) {
            throw new IllegalArgumentException("DLQ event type header is invalid");
        }
        if (record.value() == null || record.value().isBlank() || record.value().length() > 1_048_576) {
            throw new IllegalArgumentException("DLQ payload must be non-empty and at most 1 MiB");
        }
        String reason = optionalHeader(record, "dead-letter-reason");
        if (reason == null) reason = "broker-dead-letter";
        String cause = optionalHeader(record, "dead-letter-cause");
        String identity = identity(clusterId, originalTopic, originalPartition, originalOffset);
        return store.capture(new CapturedDeadLetter(identity, clusterId, originalTopic,
                originalPartition, originalOffset, tenantId, eventType, record.value(),
                reason.length() > 1000 ? reason.substring(0, 1000) : reason,
                cause == null ? null : cause.substring(0, Math.min(1000, cause.length())),
                Instant.now()));
    }

    static String identity(String clusterId, String topic, int partition, long offset) {
        String source = clusterId + "\n" + topic + "\n" + partition + "\n" + offset;
        try {
            return "kdlq-" + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(source.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private static String requiredHeader(ConsumerRecord<?, ?> record, String name) {
        String value = optionalHeader(record, name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("DLQ record is missing required header " + name);
        }
        return value;
    }

    private static String optionalHeader(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }

    private static int parseNonNegative(String value, String name) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 0) throw new NumberFormatException("negative");
            return parsed;
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Invalid " + name, invalid);
        }
    }

    private static long parseNonNegativeLong(String value, String name) {
        try {
            long parsed = Long.parseLong(value);
            if (parsed < 0) throw new NumberFormatException("negative");
            return parsed;
        } catch (NumberFormatException invalid) {
            throw new IllegalArgumentException("Invalid " + name, invalid);
        }
    }
}
