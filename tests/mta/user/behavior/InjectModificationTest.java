package mta.user.behavior;

import mta.maude.module.renderer.BehaviorDeviationSpecificationRenderer;
import mta.user.exploitability.BehaviorDslRenderer;

import java.nio.file.Path;

/** Checks direct inject syntax from a CVE fixture through Maude rendering. */
public final class InjectModificationTest {
    private InjectModificationTest() { }

    public static void main(String[] args) {
        BehaviorSpecLoader loader = new BehaviorSpecLoader();
        BehaviorDeviationSpecificationRenderer renderer = new BehaviorDeviationSpecificationRenderer();

        BehaviorDeviationSpecification fixture = loader.loadBehaviorDeviationSpecification(
                Path.of("tests/fixtures/old/cve-2021-44718/deviation.dsl"));
        String fixtureMaude = renderer.render(fixture);
        check(fixture.getBehaviorSpecs().get(0).getModificationSpecs().get(0)
                        instanceof BehaviorModificationSpec.Inject,
                "the CVE fixture must use the direct inject modification");
        check(fixtureMaude.contains("ruleLabel('buildServerCertificateV2)"),
                "injection must occur at the server Certificate step");
        check(fixtureMaude.contains("inject(tls-12-client-hello)"),
                "the direct inject modification must render as a Maude inject term");
        String roundTripDsl = new BehaviorDslRenderer().render(fixture);
        check(loader.loadBehaviorDeviationSpecificationFromString(roundTripDsl)
                        .getBehaviorSpecs().get(0).getModificationSpecs().get(0)
                        instanceof BehaviorModificationSpec.Inject,
                "rendered DSL must preserve direct inject syntax");

        BehaviorDeviationSpecification parameterized = loader.loadBehaviorDeviationSpecificationFromString("""
                BehaviorDeviationSpecification:
                  - BehaviorId: nestedInject
                    Parameters: messageType
                    Conditions: ruleLabel = buildServerCertificateV2
                    Modifications: inject($messageType)
                    ParameterInstances:
                      - $messageType: tls-12-change-cipher-spec(false)
                """);
        String parameterizedMaude = renderer.render(parameterized);
        check(parameterizedMaude.contains("inject(tls-12-change-cipher-spec(false))"),
                "inject arguments must support nested terms and parameter substitution");

        BehaviorDeviationSpecification zeroMaster = loader.loadBehaviorDeviationSpecificationFromString("""
                BehaviorDeviationSpecification:
                  - BehaviorId: zeroMasterCcs
                    Conditions: ruleLabel = injectClient
                    Modifications: inject(tls-12-change-cipher-spec(true, zeroNonce))
                  - BehaviorId: zeroMasterFinished
                    Conditions: ruleLabel = injectClient
                    Modifications: inject(tls-12-finished(zeroNonce))
                """);
        String zeroMasterMaude = renderer.render(zeroMaster);
        check(zeroMasterMaude.contains("inject(tls-12-change-cipher-spec(true, zeroNonce))")
                        && zeroMasterMaude.contains("inject(tls-12-finished(zeroNonce))"),
                "explicit zero-master P5 selectors must survive DSL-to-Maude lowering");

        BehaviorDeviationSpecification legacy = loader.loadBehaviorDeviationSpecificationFromString("""
                BehaviorDeviationSpecification:
                  - BehaviorId: legacyInject
                    Conditions: ruleLabel = mitmInject
                    Modifications: maude("inject(tls-12-client-hello)")
                """);
        check(renderer.render(legacy).contains("inject(tls-12-client-hello)"),
                "existing raw Maude inject specifications must remain readable");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
