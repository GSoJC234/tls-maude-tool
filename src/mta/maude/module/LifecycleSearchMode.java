package mta.maude.module;

/** Normal connection transitions available while evaluating an internal anyStep. */
public enum LifecycleSearchMode {
    BASELINE(null),
    RESUME_V3("resumeV3Lifecycle"),
    RESUME_V3_AFTER_HRR("resumeV3Lifecycle"),
    RESUME_V2("resumeV2Lifecycle"),
    FULL_RECONNECT("fullReconnectLifecycle"),
    RENEGOTIATE_V2("renegotiateV2Lifecycle");

    private final String maudeTerm;

    LifecycleSearchMode(String maudeTerm) {
        this.maudeTerm = maudeTerm;
    }

    public String anyStepTerm() {
        return maudeTerm == null ? "anyStep" : "anyStepWithLifecycle(" + maudeTerm + ")";
    }

    public String manifestValue() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
