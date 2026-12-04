package tech.kayys.numou.event.adapter.kafka;

import io.smallrye.mutiny.Uni;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort;
import tech.kayys.numou.event.spi.port.DeadLetterCaptureStorePort.CapturedDeadLetter;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class KafkaDeadLetterCaptureAdapterTest {
    private static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Test
    void derivesStableIdentityFromOriginalSourceCoordinatesAndPreservesPayload() {
        AtomicReference<CapturedDeadLetter> captured = new AtomicReference<>();
        DeadLetterCaptureStorePort store = acceptingStore(captured::set);
        KafkaDeadLetterCaptureAdapter adapter = new KafkaDeadLetterCaptureAdapter(store, "cluster-west");
        ConsumerRecord<String, String> record = deadLetter("original-payload");

        assertThat(adapter.capture(record).await().indefinitely())
                .isEqualTo(DeadLetterCaptureStorePort.CaptureResult.INSERTED);
        assertThat(captured.get().tenantId()).isEqualTo(TENANT);
        assertThat(captured.get().sourceTopic()).isEqualTo("orders.v1");
        assertThat(captured.get().sourcePartition()).isEqualTo(3);
        assertThat(captured.get().sourceOffset()).isEqualTo(42L);
        assertThat(captured.get().payload()).isEqualTo("original-payload");
        assertThat(captured.get().eventType()).isEqualTo("order.created");
        assertThat(captured.get().deadLetterRecordId())
                .isEqualTo(KafkaDeadLetterCaptureAdapter.identity("cluster-west", "orders.v1", 3, 42));
        assertThat(captured.get().deadLetterRecordId())
                .isNotEqualTo(KafkaDeadLetterCaptureAdapter.identity("cluster-east", "orders.v1", 3, 42));
    }

    @Test
    void rejectsMissingTenantRatherThanTrustingCallerSuppliedTenant() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>("dlq", 0, 1L, "key", "payload");
        header(record, "dead-letter-topic", "orders.v1");
        header(record, "dead-letter-partition", "3");
        header(record, "dead-letter-offset", "42");
        header(record, "numou-event-type", "order.created");
        KafkaDeadLetterCaptureAdapter adapter = new KafkaDeadLetterCaptureAdapter(
                acceptingStore(ignored -> {}), "cluster-west");

        assertThatThrownBy(() -> adapter.capture(record))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("trusted tenant");
    }

    @Test
    void rejectsInvalidSourceCoordinates() {
        ConsumerRecord<String, String> record = deadLetter("payload");
        header(record, "dead-letter-offset", "-1");
        KafkaDeadLetterCaptureAdapter adapter = new KafkaDeadLetterCaptureAdapter(
                candidate -> Uni.createFrom().item(DeadLetterCaptureStorePort.CaptureResult.INSERTED),
                "cluster-west");
        assertThatThrownBy(() -> adapter.capture(record))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("dead-letter-offset");
    }

    private static DeadLetterCaptureStorePort acceptingStore(
            java.util.function.Consumer<CapturedDeadLetter> onCapture) {
        return new DeadLetterCaptureStorePort() {
            @Override public Uni<CaptureResult> capture(CapturedDeadLetter record) {
                onCapture.accept(record);
                return Uni.createFrom().item(CaptureResult.INSERTED);
            }
            @Override public Uni<java.util.Optional<CapturedDeadLetter>> find(UUID tenantId, String id) {
                return Uni.createFrom().item(java.util.Optional.empty());
            }
        };
    }

    private static ConsumerRecord<String, String> deadLetter(String payload) {
        ConsumerRecord<String, String> record = new ConsumerRecord<>("numou.events.dead-letter", 0, 100L, "key", payload);
        header(record, "dead-letter-topic", "orders.v1");
        header(record, "dead-letter-partition", "3");
        header(record, "dead-letter-offset", "42");
        header(record, "dead-letter-reason", "handler retries exhausted");
        header(record, "dead-letter-cause", "IllegalStateException");
        header(record, "numou-tenant-id", TENANT.toString());
        header(record, "numou-event-type", "order.created");
        return record;
    }

    private static void header(ConsumerRecord<String, String> record, String name, String value) {
        record.headers().remove(name);
        record.headers().add(new RecordHeader(name, value.getBytes(StandardCharsets.UTF_8)));
    }
}
