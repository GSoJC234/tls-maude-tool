package mta.scenario.antlr;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.tools.ToolProvider;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Checks the model-to-Java boundary for a TLS 1.2 P5 master-secret override. */
public final class EndpointInjectionSecretScenarioTest {
    private EndpointInjectionSecretScenarioTest() { }

    public static void main(String[] args) throws Exception {
        String zero = transform("prepareEndpointInjection(N1 . CI, c[TLS-12], "
                + "c[TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256], 2, false, zeroNonce);");
        check(zero.contains("Tls12MasterSecretSource.ZERO_48"),
                "Explicit zero master secret lost at the Java boundary: " + zero);
        check(!zero.contains("Random.ZERO_NONCE"),
                "Master secret must not use the generic 32-byte nonce path");

        String current = transform("prepareEndpointInjection(N1 . CI, c[TLS-12], "
                + "c[TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256], 2, true, noNonce);");
        check(current.contains("Tls12MasterSecretSource.CURRENT"),
                "Ordinary P5 source must retain the current context");

        String legacy = transform("prepareEndpointInjection(N1 . CI, c[TLS-12], "
                + "c[TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256], 2, true);");
        check(!legacy.contains("Tls12MasterSecretSource"),
                "Existing five-argument P5 scenarios must remain compatible");

        boolean rejected = false;
        try {
            transform("prepareEndpointInjection(N1 . CI, c[TLS-12], "
                    + "c[TLS-ECDHE-ECDSA-WITH-AES-128-GCM-SHA256], 2, true, nonce(N1 . CI, 7));");
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected, "An abstract nonce must not silently become a zero master secret");
        compileGenerated(zero + current + legacy);
    }

    private static String transform(String scenario) {
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scenario))));
        String generated = new ScenarioTransformVisitor().visit(parser.program());
        check(parser.getNumberOfSyntaxErrors() == 0, "P5 scenario did not parse: " + scenario);
        return generated;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void compileGenerated(String statements) throws Exception {
        Path directory = Files.createTempDirectory("p5-zero-master-java-");
        Path source = directory.resolve("P5ZeroMasterCompilation.java");
        Files.writeString(source, "import mta.maude.constant.*;\n"
                + "import mta.protocol.*;\n"
                + "import mta.scenario.session.TLSSession;\n"
                + "public class P5ZeroMasterCompilation {\n"
                + "  void build(TLSSession session) {\n"
                + statements + "\n  }\n}\n");
        int exit = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-proc:none", "-encoding", "UTF-8",
                "-classpath", System.getProperty("java.class.path"),
                "-d", directory.toString(), source.toString());
        check(exit == 0, "P5 master-secret scenario transformed to uncompilable Java");
    }
}
