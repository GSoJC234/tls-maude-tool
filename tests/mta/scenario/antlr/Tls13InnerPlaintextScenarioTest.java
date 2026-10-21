package mta.scenario.antlr;

import mta.user.common.ByteReferenceRegistry;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.nio.file.Files;
import java.nio.file.Path;

/** A zero-length invalidByte value reaches the three-argument encrypt call unchanged. */
public final class Tls13InnerPlaintextScenarioTest {
    private Tls13InnerPlaintextScenarioTest() {}

    public static void main(String[] args) throws Exception {
        Path root = Path.of("tests/fixtures/cve-2024-0901");
        String scenario = Files.readString(root.resolve("attack.tester_scenario"));
        ByteReferenceRegistry registry = ByteReferenceRegistry.forScenario(scenario,
                root.resolve("tlsprofile-5.6.6.dsl"),
                root.resolve("deviation-attack.dsl"), null);
        if (registry == null || registry.resolve("B0", true).length != 0) {
            throw new AssertionError("invalidByteRef(B0) must resolve to zero bytes");
        }

        String encryptLine = "v[13] := encrypt(N1 . CI, v[12], invalidByteRef(B0));";
        if (!scenario.contains(encryptLine)) {
            throw new AssertionError("Fixture no longer contains the three-argument encrypt call");
        }
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(encryptLine))));
        String transformed = new ScenarioTransformVisitor().visit(parser.program());
        if (parser.getNumberOfSyntaxErrors() != 0
                || !transformed.contains("session.encrypt(\"N1 . CI\", v12, "
                        + "session.byteRef(\"B0\", true))")) {
            throw new AssertionError("Three-argument encrypt scen failed to round-trip: "
                    + parser.getNumberOfSyntaxErrors() + " / " + transformed);
        }
    }
}
