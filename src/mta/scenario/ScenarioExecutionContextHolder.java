package mta.scenario;

import mta.user.common.ByteReferenceRegistry;

public final class ScenarioExecutionContextHolder {

    private static final ThreadLocal<TargetExecutionMetadata> TARGET_METADATA = new ThreadLocal<>();
    private static final ThreadLocal<MitmRuntimeConfig> MITM_CONFIG = new ThreadLocal<>();
    private static final ThreadLocal<ByteReferenceRegistry> BYTE_REFERENCES = new ThreadLocal<>();

    private ScenarioExecutionContextHolder() {
    }

    public static void set(TargetExecutionMetadata metadata) {
        TARGET_METADATA.set(metadata == null ? TargetExecutionMetadata.empty() : metadata);
    }

    public static TargetExecutionMetadata currentOrEmpty() {
        TargetExecutionMetadata metadata = TARGET_METADATA.get();
        return metadata == null ? TargetExecutionMetadata.empty() : metadata;
    }

    public static void setMitmConfig(MitmRuntimeConfig config) {
        if (config == null) {
            MITM_CONFIG.remove();
        } else {
            MITM_CONFIG.set(config);
        }
    }

    public static MitmRuntimeConfig currentMitmConfig() {
        return MITM_CONFIG.get();
    }

    public static void setByteReferences(ByteReferenceRegistry registry) {
        if (registry == null) {
            BYTE_REFERENCES.remove();
        } else {
            BYTE_REFERENCES.set(registry);
        }
    }

    public static byte[] resolveBytes(String id, boolean invalid) {
        ByteReferenceRegistry registry = BYTE_REFERENCES.get();
        if (registry == null) {
            throw new IllegalArgumentException("No byte reference bindings are active for " + id);
        }
        return registry.resolve(id, invalid);
    }

    public static void clear() {
        TARGET_METADATA.remove();
        MITM_CONFIG.remove();
        BYTE_REFERENCES.remove();
    }
}
