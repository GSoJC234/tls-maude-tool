package mta.user.behavior;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.regex.Pattern;
import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.renderer.BehaviorDeviationSpecificationRenderer;
import mta.user.common.ByteReferenceRegistry;
import mta.user.profile.TLSProfileLoader;
import mta.user.scenario.ScenarioSpecLoader;

/** Both malformed fixture values remain byte references through Maude. */
public final class NewSessionTicketSizeDeviationTest {
    private NewSessionTicketSizeDeviationTest() {}

    public static void main(String[] args) {
        checkInvalidReference("tests/fixtures/old/cve-2022-38153/deviation.dsl");
        checkInvalidReference("tests/fixtures/papers/dy-fuzzer/table2-5/deviation.dsl");
    }

    private static GeneratedTestModuleSpec lower(String fixture) {
        Path directory = Path.of(fixture).getParent();
        Path profile = directory.resolve("tlsprofile.dsl");
        BehaviorDeviationSpecification specification = new BehaviorSpecLoader()
                .loadBehaviorDeviationSpecification(Path.of(fixture));
        GeneratedTestModuleSpec spec = new GeneratedTestModuleSpec();
        spec.setTlsProfiles(new TLSProfileLoader().loadTLSProfiles(profile));
        spec.setBehaviorDeviationSpecification(specification);
        spec.setScenarioSpec(new ScenarioSpecLoader()
                .loadScenarioSpec(directory.resolve("scenario.dsl")));
        spec.setByteReferences(ByteReferenceRegistry.lower(spec, profile));
        return spec;
    }

    private static void checkInvalidReference(String fixture) {
        GeneratedTestModuleSpec spec = lower(fixture);
        String maude = new BehaviorDeviationSpecificationRenderer()
                .render(spec.getBehaviorDeviationSpecification());
        var match = Pattern.compile(
                "setM\\(#newSessionTicketSize, mv\\[invalidByteRef\\((\\d+)\\)\\]\\)")
                .matcher(maude);
        if (!match.find() || !Arrays.equals(
                spec.getByteReferences().resolve(match.group(1), true),
                new byte[] {0x02, (byte) 0xbc})) {
            throw new AssertionError(fixture
                    + " must preserve the 02 BC ticket size as an invalidByteRef");
        }
    }
}
