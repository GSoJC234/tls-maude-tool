package mta.scenario.antlr;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** The parser preserves a numeric byte reference in the three-argument encrypt call. */
public final class Tls13InnerPlaintextScenarioTest {
    private Tls13InnerPlaintextScenarioTest() {}

    public static void main(String[] args) throws Exception {
        String encryptLine = "v[13] := encrypt(N1 . CI, v[12], invalidByteRef(0));";
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(encryptLine))));
        String transformed = new ScenarioTransformVisitor().visit(parser.program());
        if (parser.getNumberOfSyntaxErrors() != 0
                || !transformed.contains("session.encrypt(\"N1 . CI\", v12, "
                        + "session.byteRef(\"0\", true))")) {
            throw new AssertionError("Three-argument encrypt scen failed to round-trip: "
                    + parser.getNumberOfSyntaxErrors() + " / " + transformed);
        }
    }
}
