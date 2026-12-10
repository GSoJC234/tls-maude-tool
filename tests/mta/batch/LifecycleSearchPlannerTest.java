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
                LifecycleSearchMode.BASELINE, LifecycleSearchMode.RESUME_V3,
                LifecycleSearchMode.RESUME_V3_AFTER_HRR);
        assertModes(LifecycleSearchPlanner.modes(ticket, fixed, false),
                LifecycleSearchMode.BASELINE);
        assertModes(LifecycleSearchPlanner.modes(ticket,
                scenarios.loadScenarioSpec(ticketCase.resolve("scenario.dsl")), true),
                LifecycleSearchMode.BASELINE);

        String rendered = new ScenarioPropertyRenderer().renderEq(
                "scenarioProperty", fixed, ticket, LifecycleSearchMode.RESUME_V3);
        if (!rendered.contains("anyStepWithLifecycle(resumeV3Lifecycle)")
                || !rendered.contains("@nthHandshake = av[2] and")) {
            throw new AssertionError("Resume search did not require the second handshake: " + rendered);
        }
        String legacy = new ScenarioPropertyRenderer().renderEq("scenarioProperty", fixed, ticket);
        if (legacy.contains("anyStepWithLifecycle") || legacy.contains("@nthHandshake = av[2]")
                || !legacy.contains("anyStep")) {
            throw new AssertionError("Legacy rendering changed: " + legacy);
        }
        String resume2 = new ScenarioPropertyRenderer().renderEq(
                "scenarioProperty", fixed, ticket, LifecycleSearchMode.RESUME_V2);
        if (resume2.contains("@nthHandshake = av[2]")) {
            throw new AssertionError("TLS 1.2 lifecycle rendering changed: " + resume2);
        }

        Path hrrCase = Path.of("tests/fixtures/old/cve-2026-34873/tlsprofile.dsl");
        TLSProfiles hrrProfile = profiles.loadTLSProfiles(hrrCase);
        assertModes(LifecycleSearchPlanner.modes(hrrProfile, fixed, true),
                LifecycleSearchMode.BASELINE, LifecycleSearchMode.RESUME_V3,
                LifecycleSearchMode.RESUME_V3_AFTER_HRR);
        TLSProfiles twoTicketHrr = profiles.loadTLSProfilesFromString(
                Files.readString(hrrCase).replace("newSessionTicketCount: 1",
                        "newSessionTicketCount: 2"));
        assertModes(LifecycleSearchPlanner.modes(twoTicketHrr, fixed, true),
                LifecycleSearchMode.BASELINE, LifecycleSearchMode.RESUME_V3,
                LifecycleSearchMode.RESUME_V3_AFTER_HRR);
        String afterHrr = new ScenarioPropertyRenderer().renderEq(
                "scenarioProperty", fixed, hrrProfile, LifecycleSearchMode.RESUME_V3_AFTER_HRR);
        if (!afterHrr.contains("anyStepWithLifecycle(resumeV3Lifecycle)")
                || !afterHrr.contains("@nthHandshake = av[2]")
                || !afterHrr.contains("@clientState = av[V3C-SEC-INIT]")) {
            throw new AssertionError("HRR search did not select second ClientHello: " + afterHrr);
        }
        if (rendered.contains("@clientState = av[V3C-SEC-INIT]")) {
            throw new AssertionError("Ordinary resumed ClientHello search was narrowed: " + rendered);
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
        String renegotiated = new ScenarioPropertyRenderer().renderEq(
                "scenarioProperty", fixed, renegotiation, LifecycleSearchMode.RENEGOTIATE_V2);
        if (!renegotiated.contains("anyStepWithLifecycle(renegotiateV2Lifecycle)")
                || !renegotiated.contains("@nthHandshake = av[2] and")) {
            throw new AssertionError("Renegotiation search did not select the second handshake: "
                    + renegotiated);
        }
    }

    private static void assertModes(List<LifecycleSearchMode> actual,
                                    LifecycleSearchMode... expected) {
        if (!actual.equals(List.of(expected))) {
            throw new AssertionError("Expected " + List.of(expected) + ", got " + actual);
        }
    }
}
