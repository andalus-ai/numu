package tech.kayys.numou.foundation.domain.entity;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AbstractAggregateRootTest {

    record TestId(UUID value)
            implements DomainId<UUID> {
    }

    record SomethingHappened(
            UUID eventId,
            Instant occurredAt
    ) implements DomainEvent {

        @Override
        public String eventType() {
            return "test.something-happened";
        }
    }

    static final class TestAggregate
            extends AbstractAggregateRoot<TestId> {

        private final TestId id;

        TestAggregate(TestId id) {
            this.id = id;
        }

        void doSomething() {
            raise(new SomethingHappened(UUID.randomUUID(), Instant.now()));
        }

        void raiseEvent(DomainEvent event) {
            raise(event);
        }

        @Override
        public TestId id() {
            return id;
        }
    }

    @Test
    void pullsAndClearsDomainEvents() {
        var aggregate = new TestAggregate(new TestId(UUID.randomUUID()));

        aggregate.doSomething();

        var events = aggregate.pullDomainEvents();

        assertEquals(1, events.size());
        assertTrue(aggregate.pullDomainEvents().isEmpty());
    }

    @Test
    void snapshotsPendingEventsWithoutConsumingThem() {
        var aggregate = new TestAggregate(new TestId(UUID.randomUUID()));
        aggregate.doSomething();

        var snapshot = aggregate.pendingDomainEvents();

        assertEquals(1, snapshot.size());
        assertEquals(snapshot, aggregate.pendingDomainEvents());
    }

    @Test
    void acknowledgesOnlyEventsPresentInSnapshot() {
        var aggregate = new TestAggregate(new TestId(UUID.randomUUID()));
        aggregate.doSomething();
        var snapshot = aggregate.pendingDomainEvents();
        aggregate.doSomething();

        aggregate.acknowledgeDomainEvents(snapshot);

        assertEquals(1, aggregate.pendingDomainEvents().size());
    }

    @Test
    void acknowledgementUsesEventIdentityAndOccurrenceCount() {
        var aggregate = new TestAggregate(new TestId(UUID.randomUUID()));
        DomainEvent event = new SomethingHappened(UUID.randomUUID(), Instant.now());
        aggregate.raiseEvent(event);
        var snapshot = aggregate.pendingDomainEvents();
        aggregate.raiseEvent(event);

        aggregate.acknowledgeDomainEvents(snapshot);

        assertEquals(1, aggregate.pendingDomainEvents().size());
        assertSame(event, aggregate.pendingDomainEvents().get(0));
    }

    @Test
    void eventsRemainPendingWhenTransactionDoesNotAcknowledgeSnapshot() {
        var aggregate = new TestAggregate(new TestId(UUID.randomUUID()));
        aggregate.doSomething();
        var snapshot = aggregate.pendingDomainEvents();

        // A rollback intentionally performs no acknowledgement.
        assertEquals(snapshot, aggregate.pendingDomainEvents());
    }

}
