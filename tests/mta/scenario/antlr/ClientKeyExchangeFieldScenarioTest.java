package mta.scenario.antlr;

import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Checks positional CKE byte inputs and earlier field-level overrides. */
public final class ClientKeyExchangeFieldScenarioTest {
    private ClientKeyExchangeFieldScenarioTest() {}

    public static void main(String[] args) {
        assertTransform(
                "v[7] := buildClientKeyExchange(N1 . CI, c[client-key-exchange], v[1], v[2], "
                        + "invalidByteRef(B0));",
                "Variable v7 = session.buildClientKeyExchange(\"N1 . CI\", "
                        + "session.constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE), v1, v2, "
                        + "session.byteRef(\"B0\", true));\n");
        assertTransform(
                "v[8] := buildClientKeyExchange(N1 . CI, c[client-key-exchange], v[1], v[2], "
                        + "byteRef(B0), invalidByteRef(B1));",
                "Variable v8 = session.buildClientKeyExchange(\"N1 . CI\", "
                        + "session.constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE), v1, v2, "
                        + "session.byteRef(\"B0\", false), session.byteRef(\"B1\", true));\n");
        assertTransform(
                "v[4] := buildClientKeyExchange(N1 . CI, c[client-key-exchange], v[1], v[2], "
                        + "c[encrypted-pre-master-secret], invalidByteRef(B0));",
                "Variable v4 = session.buildClientKeyExchange(\"N1 . CI\", "
                        + "session.constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE), v1, v2, "
                        + "session.constant(ClientKeyExchangeField.ENCRYPTED_PREMASTER_SECRET), "
                        + "session.byteRef(\"B0\", true));\n");
        assertTransform(
                "v[5] := buildClientKeyExchange(N1 . CI, c[client-key-exchange], v[1], v[2], "
                        + "c[psk-identity], invalidByteRef(B1));",
                "Variable v5 = session.buildClientKeyExchange(\"N1 . CI\", "
                        + "session.constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE), v1, v2, "
                        + "session.constant(ClientKeyExchangeField.PSK_IDENTITY), "
                        + "session.byteRef(\"B1\", true));\n");
        assertTransform(
                "v[6] := buildClientKeyExchange(N1 . CI, c[client-key-exchange], v[1], v[2]);",
                "Variable v6 = session.buildClientKeyExchange(\"N1 . CI\", "
                        + "session.constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE), v1, v2);\n");
        assertTransform(
                "assertEqual(c[TLS-RSA-PSK-WITH-AES-128-CBC-SHA], c[TLS-RSA-PSK-WITH-AES-128-CBC-SHA]);",
                "session.assertEqual(session.constant(CipherSuite.TLS_RSA_PSK_WITH_AES_128_CBC_SHA), "
                        + "session.constant(CipherSuite.TLS_RSA_PSK_WITH_AES_128_CBC_SHA));\n");
    }

    private static void assertTransform(String scenario, String expected) {
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scenario))));
        String actual = new ScenarioTransformVisitor().visit(parser.program());
        if (parser.getNumberOfSyntaxErrors() != 0 || !expected.equals(actual)) {
            throw new AssertionError("Unexpected ClientKeyExchange transformation: " + actual);
        }
    }
}
