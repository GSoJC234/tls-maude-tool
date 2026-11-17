package mta.scenario.antlr;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;
import mta.config.Node;
import mta.user.profile.TLSProfileLoader;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Static contract for the assumed GnuTLS RSA-PSK scenario; no network peer is required. */
public final class GnuTlsCve202642010FixtureTest {
    private GnuTlsCve202642010FixtureTest() { }

    public static void main(String[] args) throws Exception {
        Path fixture = Path.of("tests/fixtures/old/cve-2026-42010");
        Path profile = fixture.resolve("tlsprofile.dsl");
        checkScenario(fixture.resolve("assumed_scenario.tester_scenario"), profile);
    }

    private static void checkScenario(Path scenarioPath, Path profile)
            throws Exception {
        String scenario = Files.readString(scenarioPath);
        String targetVersion = new TLSProfileLoader()
                .loadTLSProfiles(profile).getTarget().getLibraryVersion();
        check("3.8.12".equals(targetVersion), "Fixture must retain the vulnerable profile");
        check(Files.readString(profile).contains("ExternalPSKKeyPath: \"/certs/external-psk.key\""),
                "Profile must retain the External PSK key path");

        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scenario))));
        Node node = new Node();
        node.setMode("client");
        node.setIp("127.0.0.1");
        node.setPort(4433);
        ScenarioTransformVisitor visitor = new ScenarioTransformVisitor();
        visitor.setNodes(List.of(node));
        String generated = visitor.visit(parser.program());
        check(parser.getNumberOfSyntaxErrors() == 0, "Assumed scen did not parse");
        check(generated.contains("session.buildClientKeyExchange(\"N1 . CI\""),
                "Assumed scen did not build RSA-PSK CKE");
        check(generated.contains("session.byteRef(\"0\", false), session.byteRef(\"1\", true)"),
                "Assumed scen lost key/identity distinction");
        check(generated.contains("session.updateContext(\"N1 . CI\", v9, true)"),
                "Assumed scen must derive RSA-PSK master secret from the composite PMS");
        check(generated.contains("session.updateContext(\"N1 . CI\", v16, false)"),
                "Assumed scen must account for the server CCS");
        check(generated.contains("session.updateContext(\"N1 . CI\", v17, false)"),
                "Assumed scen must account for the server Finished");
        check(scenario.contains("v[18] := recv(N1 . CI)"),
                "Assumed scen must receive post-handshake application data");
        check(!generated.contains("session.calculateMasterSecret"),
                "Raw RSA PMS must not replace the RSA-PSK composite PMS");
        compileGeneratedScenario(generated);
    }

    private static void compileGeneratedScenario(String generated) throws Exception {
        Path directory = Files.createTempDirectory("cve-2026-42010-scen-");
        Path source = directory.resolve("AssumedScenCompilation.java");
        Files.writeString(source,
                "import mta.maude.constant.*;\n"
                        + "import mta.protocol.*;\n"
                        + "import mta.scenario.session.TLSSession;\n"
                        + "public class AssumedScenCompilation {\n"
                        + "  void build(TLSSession session) {\n"
                        + generated
                        + "  }\n"
                        + "}\n");
        int exit = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-proc:none", "-encoding", "UTF-8",
                "-classpath", System.getProperty("java.class.path"),
                "-d", directory.toString(), source.toString());
        check(exit == 0, "Assumed scen transformed to uncompilable Java");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
