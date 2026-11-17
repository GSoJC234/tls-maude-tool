package mta.user.common;

import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.UserScenarioModuleBuilder;
import mta.maude.module.renderer.BehaviorDeviationSpecificationRenderer;

/** Checks the three fixture fields against the byte-reference Maude contract. */
public final class ByteReferenceExtensionContractTest {
    private ByteReferenceExtensionContractTest() {}

    public static void main(String[] args) {
        assertField("tests/fixtures/papers/protocol-guard/table10-72",
                "#psk-key-exchange-mode");
        assertField("tests/fixtures/old/cve-2024-30166", "#psk-binders");
        assertField("tests/fixtures/old/cve-2026-1584", "#psk-binders");
        assertField("tests/fixtures/old/cve-2026-5260", "#encryptedPreMasterSecret");
    }

    private static void assertField(String directory, String field) {
        GeneratedTestModuleSpec spec = new UserScenarioModuleBuilder()
                .fromDirectory(Path.of(directory));
        String rendered = new BehaviorDeviationSpecificationRenderer()
                .render(spec.getBehaviorDeviationSpecification());
        Pattern pattern = Pattern.compile("setM\\(" + Pattern.quote(field)
                + ", mv\\[invalidByteRef\\((\\d+)\\)\\]\\)");
        Matcher matcher = pattern.matcher(rendered);
        if (!matcher.find()) {
            throw new AssertionError("Unexpected byte-reference contract for " + directory
                    + ": " + rendered);
        }
        spec.getByteReferences().resolve(matcher.group(1), true);
    }
}
