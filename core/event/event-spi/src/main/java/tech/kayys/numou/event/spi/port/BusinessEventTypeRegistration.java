package tech.kayys.numou.event.spi.port;

/**
 * CDI extension point through which a bounded context contributes its public
 * business-event payload types to the platform serializer registry.
 *
 * <p>Implementations belong to the bounded context that owns the event contracts.
 * They must not perform I/O or depend on application request state.
 */
@FunctionalInterface
public interface BusinessEventTypeRegistration {
    void registerBusinessEventTypes(BusinessEventTypeRegistrar registrar);
}
