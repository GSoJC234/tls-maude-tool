package mta.scenario.antlr;

import mta.scenario.ScenarioRunner;
import mta.scenario.session.TLSSession;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Checks that scen hexadecimal bytes retain their exact wire representation. */
public final class ScenarioHexBytesTest {
    private ScenarioHexBytesTest() {}

    public static void main(String[] args) throws Exception {
        assertTransform("v[0] := bytes(0xFF);",
                "Variable v0 = session.bytesFromHex(\"0xFF\");\n");
        assertTransform("v[1] := bytes(0x0002BC);",
                "Variable v1 = session.bytesFromHex(\"0x0002BC\");\n");
        assertTransform("v[2] := bytes(0Xff);",
                "Variable v2 = session.bytesFromHex(\"0Xff\");\n");
        assertTransform("v[3] := bytes(255);",
                "Variable v3 = session.bytes(255);\n");
        assertTransform("addPSKExchangeModeExtension(N2 . CI, c[valid], v[18], bytes(0xFF));",
                "session.addPSKExchangeModeExtension(\"N2 . CI\", session.constant(MessageSize.VALID), "
                        + "v18, session.bytesFromHex(\"0xFF\"));\n");

        assertBytes("0xFF", new byte[] {(byte) 0xFF});
        assertBytes("0x00", new byte[] {0});
        assertBytes("0x02BC", new byte[] {0x02, (byte) 0xBC});
        assertBytes("0x0002BC", new byte[] {0, 0x02, (byte) 0xBC});
        assertBytes("0Xff", new byte[] {(byte) 0xFF});
        byte[] maximum = new byte[65535];
        Arrays.fill(maximum, (byte) 0xAB);
        assertBytes("0x" + "AB".repeat(65535), maximum);

        assertInvalidHex("0xF");
        assertInvalidHex("0xGG");
        assertInvalidHex("0x");
        assertInvalidHex("FF");
        assertInvalidHex("0x" + "AB".repeat(65536));

        String fixture = Files.readString(Path.of(
                "tests/fixtures/papers/protocol-guard/table10-72/assumed.tester_scenario"));
        parse(fixture, true);
        assertRunnerRejectsMalformedHex();
    }

    private static void assertTransform(String source, String expected) {
        ScenarioParser.ProgramContext program = parse(source, true);
        String actual = new ScenarioTransformVisitor().visit(program);
        if (!expected.equals(actual)) {
            throw new AssertionError("Unexpected scen transformation for " + source + ": " + actual);
        }
    }

    private static ScenarioParser.ProgramContext parse(String source, boolean valid) {
        CountingErrorListener errors = new CountingErrorListener();
        ScenarioLexer lexer = new ScenarioLexer(CharStreams.fromString(source));
        lexer.removeErrorListeners();
        lexer.addErrorListener(errors);
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(errors);
        ScenarioParser.ProgramContext program = parser.program();
        if (valid && errors.count != 0) {
            throw new AssertionError("Scenario syntax errors (" + errors.count + "): " + source);
        }
        if (!valid && errors.count == 0) {
            throw new AssertionError("Invalid scenario unexpectedly parsed: " + source);
        }
        return program;
    }

    private static void assertBytes(String source, byte[] expected) {
        byte[] actual = TLSSession.parseHexBytes(source);
        if (!Arrays.equals(actual, expected)) {
            throw new AssertionError("Hex bytes mismatch for " + source.substring(0, Math.min(source.length(), 20)));
        }
    }

    private static void assertInvalidHex(String source) {
        try {
            TLSSession.parseHexBytes(source);
            throw new AssertionError("Invalid hex bytes accepted: " + source.substring(0, Math.min(source.length(), 20)));
        } catch (IllegalArgumentException expected) {
            // Expected: malformed literals must not silently change the wire value.
        }
    }

    private static void assertRunnerRejectsMalformedHex() throws Exception {
        Path fixture = Path.of("tests/fixtures/papers/protocol-guard/table10-72/assumed.tester_scenario");
        ScenarioRunner runner = new ScenarioRunner(fixture, Path.of("unused.json"),
                Path.of("resources/tls-attacker/default_config.xml"), Path.of("/private/tmp"));
        Method transform = ScenarioRunner.class.getDeclaredMethod(
                "scenarioTransform", String.class, List.class);
        transform.setAccessible(true);
        try {
            transform.invoke(runner, "v[0] := bytes(0xGG);", List.of());
            throw new AssertionError("ScenarioRunner accepted malformed bytes before execution");
        } catch (InvocationTargetException exception) {
            if (!(exception.getCause() instanceof IllegalArgumentException)
                    || !exception.getCause().getMessage().contains("Invalid tester scenario")) {
                throw new AssertionError("Unexpected malformed-byte failure", exception.getCause());
            }
        }
    }

    private static final class CountingErrorListener extends BaseErrorListener {
        int count;

        @Override
        public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                int line, int charPositionInLine, String message, RecognitionException error) {
            count++;
        }
    }
}
