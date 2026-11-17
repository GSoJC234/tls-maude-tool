package mta.scenario.antlr;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** The five-argument key-share action accepts an invalid byte reference. */
public final class KeySharePublicKeyScenarioTest {
    private KeySharePublicKeyScenarioTest() {}

    public static void main(String[] args) {
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(
                        "addKeyShareEntry(N1 . CI, v[1], v[2], c[secp256r1], invalidByteRef(0));"))));
        String actual = new ScenarioTransformVisitor().visit(parser.program());
        String expected = "session.addKeyShareEntry(\"N1 . CI\", v1, v2, "
                + "session.constant(NamedGroup.SECP256R1), session.byteRef(\"0\", true));\n";
        if (parser.getNumberOfSyntaxErrors() != 0 || !expected.equals(actual)) {
            throw new AssertionError("Unexpected key-share scenario transformation: " + actual);
        }
    }
}
