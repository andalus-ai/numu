package tech.kayys.numou.reliability.adapter.postgres;

import io.smallrye.mutiny.Uni;
import io.vertx.mutiny.sqlclient.Pool;
import io.vertx.mutiny.sqlclient.Row;
import io.vertx.mutiny.sqlclient.Tuple;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import tech.kayys.numou.reliability.lease.LeaseFence;
import tech.kayys.numou.reliability.lease.LeaseGrant;
import tech.kayys.numou.reliability.spi.port.LeaseStorePort;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** PostgreSQL implementation of the cross-process, monotonically fenced lease contract. */
@ApplicationScoped
public class PgScopeLeaseStore implements LeaseStorePort {
    static final String ACQUIRE = """
            INSERT INTO platform_scope_lease
                (scope_key, owner_id, lease_id, fencing_token, expires_at, created_at, updated_at)
            VALUES ($1, $2, $3, 1,
                    clock_timestamp() + ($4::double precision * interval '1 millisecond'),
                    clock_timestamp(), clock_timestamp())
            ON CONFLICT (scope_key) DO UPDATE
               SET owner_id = EXCLUDED.owner_id,
                   lease_id = EXCLUDED.lease_id,
                   fencing_token = platform_scope_lease.fencing_token + 1,
                   expires_at = clock_timestamp() + ($4::double precision * interval '1 millisecond'),
                   updated_at = clock_timestamp()
             WHERE platform_scope_lease.expires_at <= clock_timestamp()
            RETURNING scope_key, owner_id, lease_id, fencing_token, expires_at
            """;

    static final String RENEW = """
            UPDATE platform_scope_lease
               SET expires_at = clock_timestamp() + ($5::double precision * interval '1 millisecond'),
                   updated_at = clock_timestamp()
             WHERE scope_key = $1 AND owner_id = $2 AND lease_id = $3
               AND fencing_token = $4 AND expires_at > clock_timestamp()
            RETURNING scope_key, owner_id, lease_id, fencing_token, expires_at
            """;

    static final String RELEASE = """
            UPDATE platform_scope_lease
               SET expires_at = clock_timestamp(), updated_at = clock_timestamp()
             WHERE scope_key = $1 AND owner_id = $2 AND lease_id = $3
               AND fencing_token = $4 AND expires_at > clock_timestamp()
            """;

    @Inject Pool pool;

    @Override
    public Uni<Optional<LeaseGrant>> tryAcquire(String scopeKey, UUID ownerId, UUID leaseId, Duration ttl) {
        validate(scopeKey, ownerId, leaseId, ttl);
        return pool.preparedQuery(ACQUIRE).execute(Tuple.of(scopeKey, ownerId, leaseId, ttl.toMillis()))
                .map(rows -> rows.iterator().hasNext()
                        ? Optional.of(toGrant(rows.iterator().next())) : Optional.empty());
    }

    @Override
    public Uni<Optional<LeaseGrant>> renew(LeaseFence fence, Duration ttl) {
        Objects.requireNonNull(fence, "fence cannot be null");
        validateTtl(ttl);
        return pool.preparedQuery(RENEW).execute(Tuple.of(fence.scopeKey(), fence.ownerId(), fence.leaseId(),
                        fence.fencingToken(), ttl.toMillis()))
                .map(rows -> rows.iterator().hasNext()
                        ? Optional.of(toGrant(rows.iterator().next())) : Optional.empty());
    }

    @Override
    public Uni<Boolean> release(LeaseFence fence) {
        Objects.requireNonNull(fence, "fence cannot be null");
        return pool.preparedQuery(RELEASE).execute(Tuple.of(fence.scopeKey(), fence.ownerId(), fence.leaseId(),
                        fence.fencingToken()))
                .map(rows -> rows.rowCount() > 0);
    }

    private static void validate(String scopeKey, UUID ownerId, UUID leaseId, Duration ttl) {
        if (scopeKey == null || scopeKey.isBlank() || scopeKey.length() > 512) {
            throw new IllegalArgumentException("scopeKey must contain 1..512 characters");
        }
        Objects.requireNonNull(ownerId, "ownerId cannot be null");
        Objects.requireNonNull(leaseId, "leaseId cannot be null");
        validateTtl(ttl);
    }

    private static void validateTtl(Duration ttl) {
        Objects.requireNonNull(ttl, "ttl cannot be null");
        if (ttl.isNegative() || ttl.isZero() || ttl.toMillis() < 1) {
            throw new IllegalArgumentException("ttl must be at least one millisecond");
        }
    }

    private static LeaseGrant toGrant(Row row) {
        return new LeaseGrant(new LeaseFence(row.getString("scope_key"), row.getUUID("owner_id"),
                row.getUUID("lease_id"), row.getLong("fencing_token")),
                row.getOffsetDateTime("expires_at").toInstant());
    }
}
