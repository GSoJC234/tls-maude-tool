package mta.scenario.antlr;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;
import mta.config.Node;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Ensures every fixture uses and compiles against the canonical explicit-algorithm builder. */
public final class ECDHEServerKeyExchangeFixtureTest {
    private static final List<Path> SCENARIOS =
            List.of(
                    Path.of("tests/fixtures/old/cve-2021-44718/assumed_scenario.tester_scenario"),
                    Path.of("tests/fixtures/old/cve-2022-38153/assumed_scenario.tester_scenario"),
                    Path.of("tests/fixtures/old/cve-2026-25834/assumed_scenario.tester_scenario"),
                    Path.of("tests/fixtures/papers/dy-fuzzer/table2-5/assumed.tester_scenario"),
                    Path.of("tests/fixtures/papers/tls-anvil/case1/case06/assumed.tester_scenario"),
                    Path.of("tests/fixtures/papers/tls-anvil/case2/case08/assumed.tester_scenario"),
                    Path.of("tests/fixtures/papers/tls-anvil/case5/case07/assumed.tester_scenario"));

    private ECDHEServerKeyExchangeFixtureTest() {}

    public static void main(String[] args) throws Exception {
        for (Path scenario : SCENARIOS) {
            checkScenario(scenario);
        }
    }

    private static void checkScenario(Path scenarioPath) throws Exception {
        String source = Files.readString(scenarioPath);
        check(
                !source.contains("buildECDHEServerKeyExchangeWithSignature"),
                scenarioPath + " still uses the compatibility alias");

        ScenarioParser parser =
                new ScenarioParser(
                        new CommonTokenStream(
                                new ScenarioLexer(CharStreams.fromString(source))));
        Node node = new Node();
        node.setMode("server");
        node.setIp("127.0.0.1");
        node.setPort(4433);
        ScenarioTransformVisitor visitor = new ScenarioTransformVisitor();
        visitor.setNodes(List.of(node));
        String generated = visitor.visit(parser.program());

        check(parser.getNumberOfSyntaxErrors() == 0, scenarioPath + " did not parse");
        check(
                generated.contains("session.buildECDHEServerKeyExchange("),
                scenarioPath + " did not generate the canonical builder call");
        check(
                generated.contains("SignatureAlgorithm.ECDSA_SHA256")
                        || generated.contains("SignatureAlgorithm.ECDSA_SHA224")
                        || generated.contains("SignatureAlgorithm.RSA_SHA256"),
                scenarioPath + " did not preserve an explicit signature algorithm");
        compileGeneratedScenario(scenarioPath, generated);
    }

    private static void compileGeneratedScenario(Path scenarioPath, String generated)
            throws Exception {
        Path directory = Files.createTempDirectory("ecdhe-ske-fixture-");
        Path source = directory.resolve("AssumedScenCompilation.java");
        Files.writeString(
                source,
                "import mta.maude.constant.*;\n"
                        + "import mta.protocol.*;\n"
                        + "import mta.scenario.session.TLSSession;\n"
                        + "public class AssumedScenCompilation {\n"
                        + "  void build(TLSSession session) {\n"
                        + generated
                        + "  }\n"
                        + "}\n");
        int exit =
                ToolProvider.getSystemJavaCompiler()
                        .run(
                                null,
                                null,
                                null,
                                "-proc:none",
                                "-encoding",
                                "UTF-8",
                                "-classpath",
                                System.getProperty("java.class.path"),
                                "-d",
                                directory.toString(),
                                source.toString());
        check(exit == 0, scenarioPath + " transformed to uncompilable Java");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
