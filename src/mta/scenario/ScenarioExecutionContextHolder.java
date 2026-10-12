package mta.scenario;

public final class ScenarioExecutionContextHolder {

    private static final ThreadLocal<TargetExecutionMetadata> TARGET_METADATA = new ThreadLocal<>();
    private static final ThreadLocal<MitmRuntimeConfig> MITM_CONFIG = new ThreadLocal<>();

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

    public static void clear() {
        TARGET_METADATA.remove();
        MITM_CONFIG.remove();
    }
}
