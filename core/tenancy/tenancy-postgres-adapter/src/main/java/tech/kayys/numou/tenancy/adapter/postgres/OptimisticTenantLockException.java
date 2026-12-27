package tech.kayys.numou.tenancy.adapter.postgres;

/** A tenant aggregate was saved using a stale version. */
public final class OptimisticTenantLockException extends RuntimeException {
    public OptimisticTenantLockException(String message) { super(message); }
}