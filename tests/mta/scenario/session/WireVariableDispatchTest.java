package mta.scenario.session;

import de.rub.nds.tlsattacker.core.constants.CipherSuite;
import de.rub.nds.tlsattacker.core.constants.CompressionMethod;
import de.rub.nds.tlsattacker.core.constants.HandshakeMessageType;
import de.rub.nds.tlsattacker.core.constants.NamedGroup;
import de.rub.nds.tlsattacker.core.constants.ProtocolVersion;
import de.rub.nds.tlsattacker.core.protocol.message.HeartbeatMessage;
import de.rub.nds.tlsattacker.core.protocol.message.ServerHelloMessage;
import de.rub.nds.tlsattacker.core.state.State;
import de.rub.nds.tlsattacker.core.workflow.WorkflowTrace;
import de.rub.nds.tlsattacker.core.workflow.action.TlsAction;
import de.rub.nds.tlsattacker.core.workflow.action.custom.BuildHeartbeatAction;
import de.rub.nds.tlsattacker.core.workflow.action.custom.BuildRSAClientKeyExchangeAction;
import de.rub.nds.tlsattacker.core.workflow.action.custom.BuildServerHelloAction;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mta.protocol.Variable;
import mta.maude.constant.ClientKeyExchangeField;
import mta.scenario.variable.ConstantVariable;

/** Regression checks for enum/raw-byte dispatch without a peer or Maude executable. */
public final class WireVariableDispatchTest {
    private WireVariableDispatchTest() { }

    public static void main(String[] args) throws Exception {
        testDeferredVariableContainersRemainLive();
        testByteLengthBypassesSymbolicCategories();
        testMixedWireValuesRemainTypedAndOrdered();
        testHeartbeatValuesAreResolvedAtExecution();
        testClientKeyExchangePositionalBytesRemainDistinct();
    }

    private static void testDeferredVariableContainersRemainLive() throws Exception {
        TLSSession session = newSession();
        List<Object> suites = new ArrayList<>();
        List<Integer> lengthCategories = new ArrayList<>();
        session.buildServerHello("N1", constant(HandshakeMessageType.SERVER_HELLO),
                constant(ProtocolVersion.TLS12), new ConstantVariable<>(suites),
                constant(new byte[32]), new ConstantVariable<>(lengthCategories),
                constant(new byte[0]), constant(CompressionMethod.NULL));

        BuildServerHelloAction action = lastServerHelloAction(session);
        check(field(action, "suite_container") == suites,
                "Enum dispatch detached a deferred cipher-suite Variable container");
        check(field(action, "sessionIdLen") == lengthCategories,
                "Length dispatch detached a deferred category Variable container");
        suites.add(new byte[] {0x66, 0x66});
        lengthCategories.add(1);
        check(((List<?>) field(action, "suite_container")).size() == 1
                        && ((List<?>) field(action, "suite_container")).get(0) instanceof byte[],
                "Action cannot observe a late raw cipher-suite value");
        check(((List<?>) field(action, "sessionIdLen")).size() == 1,
                "Action cannot observe a late length-category value");
    }

    private static void testByteLengthBypassesSymbolicCategories() throws Exception {
        TLSSession session = newSession();
        Variable built = session.buildServerHello("N1", constant(HandshakeMessageType.SERVER_HELLO),
                constant(ProtocolVersion.TLS12),
                constant(CipherSuite.TLS_RSA_WITH_AES_128_CBC_SHA),
                constant(new byte[32]), constant(new byte[] {0x02}),
                constant(new byte[0]), constant(CompressionMethod.NULL));

        BuildServerHelloAction action = lastServerHelloAction(session);
        action.execute(new State());
        ServerHelloMessage message = (ServerHelloMessage) built.getValue().get(0);
        check(message.getSessionIdLength().getValue() == 2,
                "byteRef length 0x02 must mean the literal length 2, not category SMALLER");
    }

    private static void testMixedWireValuesRemainTypedAndOrdered() {
        TLSSession session = newSession();
        Variable mixed = session.wireValueList(
                constant(NamedGroup.SECP256R1),
                constant(new byte[] {(byte) 0xfe, (byte) 0xff}),
                constant(NamedGroup.SECP256R1));
        List<?> values = mixed.getValue();
        check(values.size() == 3, "A mixed wire-value list must retain all three elements");
        check(values.get(0) == NamedGroup.SECP256R1
                        && values.get(2) == NamedGroup.SECP256R1,
                "Mixed wire-value list lost its enum elements");
        check(values.get(1) instanceof byte[]
                        && Arrays.equals(new byte[] {(byte) 0xfe, (byte) 0xff},
                                (byte[]) values.get(1)),
                "Mixed wire-value list lost its raw byte element");
    }

    private static void testHeartbeatValuesAreResolvedAtExecution() throws Exception {
        TLSSession session = newSession();
        List<Object> types = new ArrayList<>();
        List<Object> declaredLengths = new ArrayList<>();
        Variable built = session.buildHeartbeat("N1", new ConstantVariable<>(types),
                new ConstantVariable<>(declaredLengths), constant(new byte[] {0x41}),
                constant(new byte[0]));
        WorkflowTrace trace = (WorkflowTrace) field(session, "trace");
        TlsAction last = trace.getTlsActions().getLast();
        check(last instanceof BuildHeartbeatAction, "Expected a BuildHeartbeatAction");
        check(field(last, "heartbeatMessageType") == types
                        && field(last, "declaredPayloadLength") == declaredLengths,
                "Heartbeat setters must retain live Variable lists");
        types.add(new byte[] {0x01});
        declaredLengths.add(new byte[] {0x00, 0x02});
        last.execute(new State());
        HeartbeatMessage message = (HeartbeatMessage) built.getValue().get(0);
        check(message.getPayloadLength().getValue() == 2,
                "Heartbeat byteRef length must be an exact literal, not a symbolic category");
    }

    private static void testClientKeyExchangePositionalBytesRemainDistinct() throws Exception {
        TLSSession rsaSession = newSession();
        Variable ciphertext = constant(new byte[] {1});
        rsaSession.buildClientKeyExchange("N1",
                constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE),
                new ConstantVariable<>(new ArrayList<>()), constant(new byte[48]), ciphertext);
        BuildRSAClientKeyExchangeAction rsaAction = lastCkeAction(rsaSession);
        check(field(rsaAction, "encryptedPreMasterSecret") == ciphertext.getValue(),
                "Five-argument RSA CKE must override only the wire ciphertext");
        check(field(rsaAction, "pskKey") == null && field(rsaAction, "pskIdentity") == null,
                "RSA ciphertext override was confused with RSA-PSK inputs");

        TLSSession pskSession = newSession();
        Variable key = constant(new byte[] {1, 2, 3, 4});
        Variable identity = constant(new byte[] {'a', 'l', 'i', 'c', 'e', 0, 'a', 'd', 'm', 'i', 'n'});
        pskSession.buildClientKeyExchange("N1",
                constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE),
                new ConstantVariable<>(new ArrayList<>()), constant(new byte[48]), key, identity);
        BuildRSAClientKeyExchangeAction pskAction = lastCkeAction(pskSession);
        check(field(pskAction, "pskKey") == key.getValue()
                        && field(pskAction, "pskIdentity") == identity.getValue(),
                "Six-argument RSA-PSK CKE must keep key and wire identity distinct");
        check(field(pskAction, "encryptedPreMasterSecret") == null,
                "RSA-PSK key was incorrectly treated as a ciphertext override");

        TLSSession legacySession = newSession();
        legacySession.buildClientKeyExchange("N1",
                constant(HandshakeMessageType.CLIENT_KEY_EXCHANGE),
                new ConstantVariable<>(new ArrayList<>()), constant(new byte[48]),
                legacySession.constant(ClientKeyExchangeField.PSK_IDENTITY), identity);
        BuildRSAClientKeyExchangeAction legacyAction = lastCkeAction(legacySession);
        check(field(legacyAction, "pskKey") == null
                        && field(legacyAction, "pskIdentity") == identity.getValue(),
                "Earlier field-selector CKE form must remain compatible");
    }

    private static TLSSession newSession() {
        return new TLSSession("resources/tls-attacker/default_config.xml");
    }

    private static <T> Variable constant(T value) {
        return new ConstantVariable<>(List.of(value));
    }

    private static BuildServerHelloAction lastServerHelloAction(TLSSession session)
            throws ReflectiveOperationException {
        WorkflowTrace trace = (WorkflowTrace) field(session, "trace");
        List<TlsAction> actions = trace.getTlsActions();
        TlsAction last = actions.get(actions.size() - 1);
        check(last instanceof BuildServerHelloAction,
                "Expected a BuildServerHelloAction after building ServerHello");
        return (BuildServerHelloAction) last;
    }

    private static BuildRSAClientKeyExchangeAction lastCkeAction(TLSSession session)
            throws ReflectiveOperationException {
        WorkflowTrace trace = (WorkflowTrace) field(session, "trace");
        TlsAction last = trace.getTlsActions().getLast();
        check(last instanceof BuildRSAClientKeyExchangeAction,
                "Expected a BuildRSAClientKeyExchangeAction");
        return (BuildRSAClientKeyExchangeAction) last;
    }

    private static Object field(Object receiver, String name) throws ReflectiveOperationException {
        Field field = receiver.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(receiver);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
