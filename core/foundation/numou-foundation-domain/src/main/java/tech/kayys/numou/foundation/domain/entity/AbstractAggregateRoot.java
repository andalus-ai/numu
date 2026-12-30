package tech.kayys.numou.foundation.domain.entity;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.foundation.domain.identifier.DomainId;

import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * Base implementation for aggregate roots.
 *
 * @param <ID> aggregate identifier
 */
public abstract class AbstractAggregateRoot<ID extends DomainId<?>>
        implements AggregateRoot<ID>, Serializable {

    private static final long serialVersionUID = 1L;

    private final List<DomainEvent> domainEvents = new ArrayList<>();
    protected ID id;
    protected Instant createdAt;
    protected Instant updatedAt;
    protected int version;

    protected AbstractAggregateRoot(ID id) {
        this.id = id;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.version = 0;
    }

    protected AbstractAggregateRoot() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.version = 0;
    }

    @Override
    public ID id() {
        return id;
    }

    public ID getId() {
        return id();
    }

    protected void setId(ID id) {
        this.id = id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public void incrementVersion() {
        this.version++;
    }

    /**
     * Registers a domain event raised by this aggregate.
     */
    protected final void raise(DomainEvent event) {
        if (event == null) {
            throw new IllegalArgumentException(
                    "Domain event cannot be null"
            );
        }

        domainEvents.add(event);
    }

    protected void registerEvent(DomainEvent event) {
        raise(event);
    }

    /**
     * Returns an immutable snapshot of pending events without consuming them.
     * The snapshot is suitable for appending to a transactional outbox.
     */
    public final List<DomainEvent> pendingDomainEvents() {
        return List.copyOf(domainEvents);
    }

    /**
     * Acknowledges only the exact event instances in a previously captured
     * snapshot. Events raised after that snapshot remain pending. Identity
     * matching is deliberate: event value equality must not acknowledge a
     * distinct event instance.
     *
     * <p>Call this only after the transaction that durably records the
     * snapshot has committed. Aggregate instances are not thread-safe and
     * must not be mutated concurrently while this method is executing.</p>
     */
    public final void acknowledgeDomainEvents(List<? extends DomainEvent> acknowledged) {
        if (acknowledged == null || acknowledged.isEmpty() || domainEvents.isEmpty()) {
            return;
        }
        IdentityHashMap<DomainEvent, Integer> remaining = new IdentityHashMap<>();
        for (DomainEvent event : acknowledged) {
            remaining.merge(event, 1, Integer::sum);
        }
        domainEvents.removeIf(event -> {
            Integer count = remaining.get(event);
            if (count == null || count == 0) {
                return false;
            }
            if (count == 1) {
                remaining.remove(event);
            } else {
                remaining.put(event, count - 1);
            }
            return true;
        });
    }

    /**
     * Returns all pending events and clears the internal collection.
     */
    @Override
    public final List<DomainEvent> pullDomainEvents() {
        if (domainEvents.isEmpty()) {
            return List.of();
        }

        final var events = List.copyOf(domainEvents);
        domainEvents.clear();

        return events;
    }

    public void clearEvents() {
        pullDomainEvents();
    }

    public List<DomainEvent> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }
}
