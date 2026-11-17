package mta.scenario.session;

import de.rub.nds.tlsattacker.core.constants.SignatureAndHashAlgorithm;
import de.rub.nds.tlsattacker.core.workflow.WorkflowTrace;
import de.rub.nds.tlsattacker.core.workflow.action.TlsAction;
import de.rub.nds.tlsattacker.core.workflow.action.custom.BuildECDHEServerKeyExchangeAction;
import java.lang.reflect.Field;
import java.util.List;
import mta.maude.constant.CurveType;
import mta.maude.constant.HandshakeMessageType;
import mta.maude.constant.NamedGroup;
import mta.maude.constant.SignatureAlgorithm;
import mta.protocol.Variable;
import mta.scenario.variable.ConstantVariable;

/** Checks that all ECDHE ServerKeyExchange entry points use the canonical action. */
public final class ECDHEServerKeyExchangeDispatchTest {
    private ECDHEServerKeyExchangeDispatchTest() {}

    public static void main(String[] args) throws Exception {
        TLSSession session = new TLSSession("resources/tls-attacker/default_config.xml");
        Variable handshakeType = session.constant(HandshakeMessageType.SERVER_KEY_EXCHANGE);
        Variable curveType = session.constant(CurveType.NAMED_CURVE);
        Variable group = session.constant(NamedGroup.SECP256R1);
        Variable ephemeralKey = constant(new byte[] {1});
        Variable signingKey = constant(new byte[] {2});
        Variable sha224 = session.constant(SignatureAlgorithm.ECDSA_SHA224);
        Variable rsaSha256 = session.constant(SignatureAlgorithm.RSA_SHA256);

        session.buildECDHEServerKeyExchange(
                "N1", handshakeType, curveType, group, ephemeralKey, signingKey, sha224);
        check(signatureAlgorithms(lastAction(session)) == sha224.getValue(),
                "Canonical builder detached or dropped its signature algorithm");

        session.buildECDHEServerKeyExchange(
                "N1", handshakeType, curveType, group, ephemeralKey, signingKey, rsaSha256);
        check(signatureAlgorithms(lastAction(session)) == rsaSha256.getValue(),
                "Canonical builder dropped the RSA signature algorithm");

        session.buildECDHEServerKeyExchangeWithSignature(
                "N1", handshakeType, curveType, group, ephemeralKey, signingKey, sha224);
        check(signatureAlgorithms(lastAction(session)) == sha224.getValue(),
                "Compatibility alias did not delegate to the canonical action");

        session.buildECDHEServerKeyExchange(
                "N1", handshakeType, curveType, group, ephemeralKey, signingKey);
        List<?> legacyAlgorithm = signatureAlgorithms(lastAction(session));
        check(legacyAlgorithm.size() == 1
                        && legacyAlgorithm.get(0) == SignatureAndHashAlgorithm.ECDSA_SHA256,
                "Legacy builder must retain its historical ECDSA/SHA-256 default");
    }

    private static BuildECDHEServerKeyExchangeAction lastAction(TLSSession session)
            throws ReflectiveOperationException {
        WorkflowTrace trace = (WorkflowTrace) field(session, "trace");
        TlsAction action = trace.getTlsActions().getLast();
        check(action instanceof BuildECDHEServerKeyExchangeAction,
                "Expected the canonical BuildECDHEServerKeyExchangeAction");
        return (BuildECDHEServerKeyExchangeAction) action;
    }

    @SuppressWarnings("unchecked")
    private static List<?> signatureAlgorithms(BuildECDHEServerKeyExchangeAction action)
            throws ReflectiveOperationException {
        return (List<?>) field(action, "signature_algorithm_container");
    }

    private static Object field(Object receiver, String name) throws ReflectiveOperationException {
        Field field = receiver.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(receiver);
    }

    private static Variable constant(byte[] value) {
        return new ConstantVariable<>(List.of(value));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
