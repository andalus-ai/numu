package tech.kayys.numou.tenancy.adapter.postgres;

/** Database failure while persisting or loading canonical tenant state. */
public final class TenantPersistenceException extends RuntimeException {
    public TenantPersistenceException(String message, Throwable cause) { super(message, cause); }
}