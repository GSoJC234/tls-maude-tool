package mta.scenario.antlr;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Checks the byte-reference extension actions emitted by the Maude model. */
public final class ByteReferenceExtensionScenarioTest {
    private ByteReferenceExtensionScenarioTest() {}

    public static void main(String[] args) {
        assertTransform(
                "addPSKExchangeModeExtension(N2 . SI, c[valid], v[0], invalidByteRef(0));",
                "session.addPSKExchangeModeExtension(\"N2 . SI\", "
                        + "session.constant(MessageSize.VALID), "
                        + "v0, session.byteRef(\"0\", true));\n");
        assertTransform(
                "setCHPreSharedKeyBinder(N2 . SI, v[0], invalidByteRef(1));",
                "session.setCHPreSharedKeyBinder(\"N2 . SI\", v0, "
                        + "session.byteRef(\"1\", true));\n");
    }

    private static void assertTransform(String scenario, String expected) {
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scenario))));
        String actual = new ScenarioTransformVisitor().visit(parser.program());
        if (parser.getNumberOfSyntaxErrors() != 0 || !expected.equals(actual)) {
            throw new AssertionError("Unexpected byte-reference extension transformation: " + actual);
        }
    }
}
