package mta.scenario.antlr;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Checks the Maude action name used for symbolic ClientHello length fields. */
public final class BuildClientHelloOldScenarioTest {
    private BuildClientHelloOldScenarioTest() {}

    public static void main(String[] args) {
        String scenario = "v[2] := buildClientHelloOld(N1 . CI, c[client-hello], "
                + "invalidByteRef(0), c[valid], c[TLS-RSA-WITH-AES-128-CBC-SHA], "
                + "v[0], c[valid], invalidByteRef(1), c[valid], c[no-compression]);";
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scenario))));
        String generated = new ScenarioTransformVisitor().visit(parser.program());
        if (parser.getNumberOfSyntaxErrors() != 0
                || !generated.contains("session.buildClientHello_old(")
                || !generated.contains("session.byteRef(\"0\", true)")
                || !generated.contains("session.byteRef(\"1\", true)")) {
            throw new AssertionError("Unexpected ClientHello transformation: " + generated);
        }
    }
}
