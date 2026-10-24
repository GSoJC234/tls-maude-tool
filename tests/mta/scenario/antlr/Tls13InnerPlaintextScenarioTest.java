package mta.scenario.antlr;

import mta.user.profile.TLSProfileLoader;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.nio.file.Files;
import java.nio.file.Path;

/** The retained scenario preserves the three-argument encrypt call. */
public final class Tls13InnerPlaintextScenarioTest {
    private Tls13InnerPlaintextScenarioTest() {}

    public static void main(String[] args) throws Exception {
        Path root = Path.of("tests/fixtures/cve-2024-0901");
        String scenario = Files.readString(root.resolve("assumed_scenario.tester_scenario"));
        String targetVersion = new TLSProfileLoader()
                .loadTLSProfiles(root.resolve("tlsprofile.dsl"))
                .getTarget().getLibraryVersion();
        if (!"5.6.6".equals(targetVersion)) {
            throw new AssertionError("Fixture must retain the vulnerable profile");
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
