package mta.scenario.antlr;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** The Maude ticket-size reference must reach the two-argument runner call. */
public final class NewSessionTicketByteRefScenarioTest {
    private NewSessionTicketByteRefScenarioTest() {}

    public static void main(String[] args) {
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(
                        "v[1] := generateTicket(invalidByteRef(0), v[0]);"))));
        String generated = new ScenarioTransformVisitor().visit(parser.program());
        String expected = "Variable v1 = session.generateTicket("
                + "session.byteRef(\"0\", true), v0);\n";
        if (parser.getNumberOfSyntaxErrors() != 0 || !expected.equals(generated)) {
            throw new AssertionError("Unexpected ticket-size reference transformation: "
                    + generated);
        }
    }
}
