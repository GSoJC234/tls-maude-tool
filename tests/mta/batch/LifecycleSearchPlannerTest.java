package mta.batch;

import mta.maude.module.LifecycleSearchMode;
import mta.maude.module.renderer.ScenarioPropertyRenderer;
import mta.user.profile.TLSProfileLoader;
import mta.user.profile.TLSProfiles;
import mta.user.scenario.ScenarioSpec;
import mta.user.scenario.ScenarioSpecLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Connection actions in the active property override implicit profile paths. */
public final class LifecycleSearchPlannerTest {
    private LifecycleSearchPlannerTest() { }

    public static void main(String[] args) throws Exception {
        TLSProfileLoader profiles = new TLSProfileLoader();
        ScenarioSpecLoader scenarios = new ScenarioSpecLoader();
        ScenarioSpec fixed = scenarios.loadScenarioSpec(
                Path.of("tests/fixtures/initial/p1-p5/scenario.dsl"));
        Path ticketCase = Path.of("tests/fixtures/papers/dy-fuzzer/table2-6");
        TLSProfiles ticket = profiles.loadTLSProfiles(ticketCase.resolve("tlsprofile.dsl"));
        assertModes(LifecycleSearchPlanner.modes(ticket, fixed, true),
                LifecycleSearchMode.BASELINE, LifecycleSearchMode.RESUME_V3);
        assertModes(LifecycleSearchPlanner.modes(ticket, fixed, false),
                LifecycleSearchMode.BASELINE);
        assertModes(LifecycleSearchPlanner.modes(ticket,
                scenarios.loadScenarioSpec(ticketCase.resolve("scenario.dsl")), true),
                LifecycleSearchMode.BASELINE);

        String rendered = new ScenarioPropertyRenderer().renderEq(
                "scenarioProperty", fixed, ticket, LifecycleSearchMode.RESUME_V3);
        if (!rendered.contains("anyStepWithLifecycle(resumeV3Lifecycle)")) {
            throw new AssertionError("Lifecycle step was not projected: " + rendered);
        }
        String legacy = new ScenarioPropertyRenderer().renderEq("scenarioProperty", fixed, ticket);
        if (legacy.contains("anyStepWithLifecycle") || !legacy.contains("anyStep")) {
            throw new AssertionError("Legacy rendering changed: " + legacy);
        }

        Path resume2Case = Path.of("tests/fixtures/old/cve-2022-38153/tlsprofile.dsl");
        assertModes(LifecycleSearchPlanner.modes(profiles.loadTLSProfiles(resume2Case), fixed, true),
                LifecycleSearchMode.BASELINE, LifecycleSearchMode.RESUME_V2);
        Path fullCase = Path.of("tests/fixtures/old/cve-2024-23744/tlsprofile.dsl");
        assertModes(LifecycleSearchPlanner.modes(profiles.loadTLSProfiles(fullCase), fixed, true),
                LifecycleSearchMode.BASELINE, LifecycleSearchMode.FULL_RECONNECT);

        Path tls12Profile = Path.of("tests/fixtures/benchmarks/patterns-spec-violations/new-bug6/tlsprofile.dsl");
        TLSProfiles tls12Ticket = profiles.loadTLSProfilesFromString(
                Files.readString(tls12Profile).replace("Version: TLS12",
                        "Version: TLS12\n    SessionTicket: true\n    newSessionTicketCount: 1"));
        assertModes(LifecycleSearchPlanner.modes(tls12Ticket, fixed, true),
                LifecycleSearchMode.BASELINE);
        TLSProfiles renegotiation = profiles.loadTLSProfilesFromString(
                Files.readString(tls12Profile).replace("Version: TLS12",
                        "Version: TLS12\n    renegotiation: true"));
        assertModes(LifecycleSearchPlanner.modes(renegotiation, fixed, true),
                LifecycleSearchMode.BASELINE, LifecycleSearchMode.RENEGOTIATE_V2);
    }

    private static void assertModes(List<LifecycleSearchMode> actual,
                                    LifecycleSearchMode... expected) {
        if (!actual.equals(List.of(expected))) {
            throw new AssertionError("Expected " + List.of(expected) + ", got " + actual);
        }
    }
}
