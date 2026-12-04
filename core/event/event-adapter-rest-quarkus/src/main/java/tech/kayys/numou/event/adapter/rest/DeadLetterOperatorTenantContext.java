package tech.kayys.numou.event.adapter.rest;

import java.util.UUID;

/**
 * Supplies the tenant established by the host's authenticated request context.
 * Implementations must not derive tenant identity from an untrusted request
 * parameter or header without validating it against the authenticated subject.
 */
public interface DeadLetterOperatorTenantContext {
    UUID currentTenantId();
}
