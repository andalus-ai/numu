package tech.kayys.numou.runtime;

import java.util.Arrays;

/**
 * Deployment topology selected by the trusted application bootstrap.
 *
 * <p>The profile describes where adapters execute; it does not change capability
 * business rules or infer remote endpoints. The composition root registers the
 * local or transport-backed providers appropriate for the selected topology.</p>
 */
public enum RuntimeCompositionProfile {
    STANDALONE("standalone"),
    MODULAR_MONOLITH("modular-monolith"),
    DISTRIBUTED_SERVICE("distributed-service");

    private final String propertyValue;

    RuntimeCompositionProfile(String propertyValue) {
        this.propertyValue = propertyValue;
    }

    public String propertyValue() {
        return propertyValue;
    }

    public static RuntimeCompositionProfile parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Runtime composition profile is required");
        }
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
        return Arrays.stream(values())
                .filter(profile -> profile.propertyValue.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported runtime composition profile '"
                        + value + "'. Supported profiles: standalone, modular-monolith, distributed-service"));
    }
}
