package tech.kayys.numou.runtime;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.TreeMap;

/**
 * Immutable, framework-neutral runtime configuration.
 *
 * <p>Configuration files use Java properties. Environment variables override
 * file values, allowing container deployments to inject configuration without
 * changing application composition code.</p>
 */
public final class RuntimeConfiguration {
    public static final String APPLICATION_ID = "numou.runtime.application-id";
    public static final String PROFILE = "numou.runtime.profile";
    public static final String CAPABILITIES = "numou.runtime.capabilities";

    private final String applicationId;
    private final String profile;
    private final Map<String, String> values;
    private final boolean explicitCapabilitySelection;
    private final java.util.Set<String> selectedCapabilities;

    private RuntimeConfiguration(String applicationId, String profile, Map<String, String> values,
                                  boolean explicitCapabilitySelection, java.util.Set<String> selectedCapabilities) {
        this.applicationId = requireText(applicationId, APPLICATION_ID);
        this.profile = RuntimeCompositionProfile.parse(requireText(profile, PROFILE)).propertyValue();
        this.values = Collections.unmodifiableMap(new TreeMap<>(values));
        this.explicitCapabilitySelection = explicitCapabilitySelection;
        this.selectedCapabilities = java.util.Collections.unmodifiableSet(new java.util.TreeSet<>(selectedCapabilities));
    }

    public static RuntimeConfiguration load(Path propertiesFile) {
        Objects.requireNonNull(propertiesFile, "Configuration path is required");
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(propertiesFile)) {
            properties.load(input);
        } catch (IOException failure) {
            throw new ApplicationRuntimeException(
                    "Unable to load runtime configuration from " + propertiesFile, failure);
        }
        return from(properties, System.getenv());
    }

    public static RuntimeConfiguration from(Properties properties, Map<String, String> environment) {
        Objects.requireNonNull(properties, "Properties are required");
        Objects.requireNonNull(environment, "Environment is required");
        Map<String, String> values = new TreeMap<>();
        properties.stringPropertyNames().forEach(key -> values.put(key, properties.getProperty(key)));

        environment.forEach((key, value) -> {
            if (key.startsWith("NUMOU_RUNTIME_") && value != null) {
                String propertyKey = "numou.runtime." + key.substring("NUMOU_RUNTIME_".length())
                        .toLowerCase(java.util.Locale.ROOT).replace('_', '-');
                values.put(propertyKey, value);
            }
        });

        String applicationId = values.get(APPLICATION_ID);
        String profile = values.getOrDefault(PROFILE, "standalone");
        if (applicationId == null || applicationId.isBlank()) {
            throw new IllegalArgumentException("Missing required runtime property " + APPLICATION_ID);
        }
        boolean explicitSelection = values.containsKey(CAPABILITIES);
        java.util.Set<String> selectedCapabilities = parseCapabilities(values.get(CAPABILITIES));
        return new RuntimeConfiguration(applicationId, profile, values, explicitSelection, selectedCapabilities);
    }

    public String applicationId() {
        return applicationId;
    }

    public String profile() {
        return profile;
    }

    public Map<String, String> values() {
        return values;
    }

    public RuntimeCompositionProfile compositionProfile() {
        return RuntimeCompositionProfile.parse(profile);
    }

    /**
     * Whether the deployment explicitly selected optional capabilities.
     * When false, the manifest's full optional capability list remains eligible.
     */
    public boolean hasExplicitCapabilitySelection() {
        return explicitCapabilitySelection;
    }

    /** Explicitly selected capability IDs; required manifest capabilities are always retained. */
    public java.util.Set<String> selectedCapabilities() {
        return selectedCapabilities;
    }

    public java.util.Optional<String> value(String key) {
        return java.util.Optional.ofNullable(values.get(key));
    }

    private static java.util.Set<String> parseCapabilities(String value) {
        if (value == null || value.isBlank()) {
            return java.util.Set.of();
        }
        java.util.Set<String> selected = new java.util.TreeSet<>();
        for (String token : value.split(",", -1)) {
            String capability = token.trim();
            if (capability.isEmpty()) {
                throw new IllegalArgumentException("Runtime capability selection contains a blank capability ID");
            }
            if (!selected.add(capability)) {
                throw new IllegalArgumentException("Duplicate selected runtime capability: " + capability);
            }
        }
        return selected;
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }
}
