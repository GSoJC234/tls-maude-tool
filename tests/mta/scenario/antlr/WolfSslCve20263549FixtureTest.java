package mta.scenario.antlr;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;
import mta.config.Node;
import mta.user.profile.TLSProfileLoader;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Static contract for the malformed ECH ClientHello supplied by the assumed scen. */
public final class WolfSslCve20263549FixtureTest {
    private WolfSslCve20263549FixtureTest() { }

    public static void main(String[] args) throws Exception {
        Path fixture = Path.of("tests/fixtures/old/cve-2026-3549");
        String scenario = Files.readString(fixture.resolve("assumed_scenario.tester_scenario"));
        String targetVersion = new TLSProfileLoader()
                .loadTLSProfiles(fixture.resolve("tlsprofile.dsl"))
                .getTarget().getLibraryVersion();
        check("5.8.4".equals(targetVersion), "Fixture must retain the vulnerable profile");

        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scenario))));
        Node node = new Node();
        node.setMode("client");
        node.setIp("127.0.0.1");
        node.setPort(4433);
        ScenarioTransformVisitor visitor = new ScenarioTransformVisitor();
        visitor.setNodes(List.of(node));
        String generated = visitor.visit(parser.program());
        check(parser.getNumberOfSyntaxErrors() == 0, "assumed ECH scen did not parse");
        check(generated.contains("session.addECHExtension(\"N1 . CI\", "),
                "scen did not add the byte-backed ECH extension");
        check(generated.contains("session.byteRef(\"0\", true)"),
                "scen lost invalidByte provenance");

        Path directory = Files.createTempDirectory("cve-2026-3549-scen-");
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
        check(exit == 0, "ECH scen transformed to uncompilable Java");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
