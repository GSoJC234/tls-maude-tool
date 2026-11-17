package mta.user.behavior;

import java.nio.file.Path;
import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.UserScenarioModuleBuilder;
import mta.maude.module.renderer.BehaviorDeviationSpecificationRenderer;

/** The fixture must retain the raw first key-share public key as a reference. */
public final class KeySharePublicKeyDeviationTest {
    private KeySharePublicKeyDeviationTest() {}

    public static void main(String[] args) {
        GeneratedTestModuleSpec spec = new UserScenarioModuleBuilder().fromDirectory(
                Path.of("tests/fixtures/old/cve-2023-45199"));
        String rendered = new BehaviorDeviationSpecificationRenderer()
                .render(spec.getBehaviorDeviationSpecification());
        if (!rendered.contains("setM(#keySharePublicKey, mv[invalidByteRef(0)])")) {
            throw new AssertionError("Missing key-share public key reference: " + rendered);
        }
        byte[] bytes = spec.getByteReferences().resolve("0", true);
        if (bytes.length == 0) {
            throw new AssertionError("The fixture public key is empty");
        }
        for (byte value : bytes) {
            if (value != 0x41) {
                throw new AssertionError("The fixture public key must retain its raw A bytes");
            }
        }
    }
}
