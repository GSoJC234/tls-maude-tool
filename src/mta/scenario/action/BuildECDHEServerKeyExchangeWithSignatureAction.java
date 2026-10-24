package mta.scenario.action;

import de.rub.nds.modifiablevariable.util.ArrayConverter;
import de.rub.nds.protocol.crypto.ec.EllipticCurve;
import de.rub.nds.protocol.crypto.ec.Point;
import de.rub.nds.protocol.crypto.ec.PointFormatter;
import de.rub.nds.tlsattacker.core.constants.EllipticCurveType;
import de.rub.nds.tlsattacker.core.constants.ECPointFormat;
import de.rub.nds.tlsattacker.core.constants.HandshakeMessageType;
import de.rub.nds.tlsattacker.core.constants.NamedGroup;
import de.rub.nds.tlsattacker.core.constants.SignatureAndHashAlgorithm;
import de.rub.nds.tlsattacker.core.crypto.TlsSignatureUtil;
import de.rub.nds.tlsattacker.core.exceptions.ActionExecutionException;
import de.rub.nds.tlsattacker.core.protocol.ProtocolMessage;
import de.rub.nds.tlsattacker.core.protocol.message.ECDHEServerKeyExchangeMessage;
import de.rub.nds.tlsattacker.core.protocol.serializer.ECDHEServerKeyExchangeSerializer;
import de.rub.nds.tlsattacker.core.state.State;
import de.rub.nds.tlsattacker.core.workflow.action.ConnectionBoundAction;
import de.rub.nds.tlsattacker.core.workflow.chooser.Chooser;
import de.rub.nds.tlsattacker.core.workflow.action.custom.RawFieldBytes;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlTransient;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.util.List;

/** Builds an ECDHE ServerKeyExchange using an explicit signature-and-hash scheme. */
@XmlRootElement(name = "BuildECDHEServerKeyExchangeWithSignatureAction")
public final class BuildECDHEServerKeyExchangeWithSignatureAction extends ConnectionBoundAction {

    @XmlTransient private List<ProtocolMessage> container;
    @XmlTransient private List<?> handshakeTypes;
    @XmlTransient private List<?> curveTypes;
    @XmlTransient private List<?> namedGroups;
    @XmlTransient private List<byte[]> ecPrivate;
    @XmlTransient private List<byte[]> signaturePrivateKey;
    @XmlTransient private List<?> signatureAlgorithms;

    public BuildECDHEServerKeyExchangeWithSignatureAction() {
        super();
    }

    public BuildECDHEServerKeyExchangeWithSignatureAction(
            String alias, List<ProtocolMessage> container) {
        super(alias);
        this.container = container;
    }

    public void setHandshakeType(List<?> value) { handshakeTypes = value; }
    public void setCurveType(List<?> value) { curveTypes = value; }
    public void setNamedCurve(List<?> value) { namedGroups = value; }
    public void setECPrivateKey(List<byte[]> value) { ecPrivate = value; }
    public void setSignatureKey(List<byte[]> value) { signaturePrivateKey = value; }
    public void setSignatureAlgorithm(List<?> value) { signatureAlgorithms = value; }

    @Override
    public void execute(State state) throws ActionExecutionException {
        ECDHEServerKeyExchangeMessage message = new ECDHEServerKeyExchangeMessage();
        message.setShouldPrepareDefault(false);
        message.prepareKeyExchangeComputations();
        message.getKeyExchangeComputations().setEcPointFormat(ECPointFormat.UNCOMPRESSED.getValue());

        byte handshakeType = RawFieldBytes.scalar(handshakeTypes, HandshakeMessageType.class,
                type -> new byte[] {type.getValue()}, 1, "ServerKeyExchange handshake type")[0];
        byte curveType = RawFieldBytes.scalar(curveTypes, EllipticCurveType.class,
                type -> new byte[] {type.getValue()}, 1, "ECDHE curve type")[0];
        NamedGroup group = RawFieldBytes.semantic(namedGroups, NamedGroup.class,
                "ECDHE named group");
        SignatureAndHashAlgorithm algorithm = RawFieldBytes.semantic(signatureAlgorithms,
                SignatureAndHashAlgorithm.class, "ServerKeyExchange signature algorithm");

        message.setType(handshakeType);
        message.setCurveType(curveType);
        message.setNamedGroup(group.getValue().clone());
        message.getKeyExchangeComputations().setNamedGroup(group.getValue());

        if (ecPrivate == null || ecPrivate.isEmpty() || signaturePrivateKey == null
                || signaturePrivateKey.isEmpty()) {
            throw new ActionExecutionException(
                    "ECDHE ServerKeyExchange requires ephemeral and signing private keys");
        }
        BigInteger privateValue = new BigInteger(1, ecPrivate.get(0));
        message.getKeyExchangeComputations().setPrivateKey(privateValue);
        BigInteger signingPrivateKey = new BigInteger(1, signaturePrivateKey.get(0));
        if (algorithm.getSignatureAlgorithm()
                == de.rub.nds.protocol.constants.SignatureAlgorithm.RSA_PKCS1) {
            if (signaturePrivateKey.size() < 2) {
                throw new ActionExecutionException(
                        "RSA ServerKeyExchange signing requires private exponent and modulus");
            }
            state.getTlsContext(getConnectionAlias()).getTalkingX509Context()
                    .setSubjectRsaPrivateKey(signingPrivateKey);
            state.getTlsContext(getConnectionAlias()).getTalkingX509Context()
                    .setSubjectRsaModulus(new BigInteger(1, signaturePrivateKey.get(1)));
        } else if (algorithm.getSignatureAlgorithm()
                == de.rub.nds.protocol.constants.SignatureAlgorithm.ECDSA) {
            state.getTlsContext(getConnectionAlias()).getTalkingX509Context()
                    .setSubjectEcPrivateKey(signingPrivateKey);
        } else {
            throw new ActionExecutionException(
                    "Unsupported TLS 1.2 ServerKeyExchange signature algorithm: " + algorithm);
        }

        byte[] publicKey;
        if (group == NamedGroup.ECDH_X25519) {
            // The test only needs a syntactically valid peer point before the client
            // decides whether to accept this unoffered group. TLS 1.2 encodes it as
            // an opaque vector; use the generated 32-byte value directly.
            publicKey = ecPrivate.get(0).clone();
            if (publicKey.length != 32) {
                throw new ActionExecutionException("X25519 ServerKeyExchange point must be 32 bytes");
            }
        } else {
            Object groupParameters = group.getGroupParameters().getGroup();
            if (!(groupParameters instanceof EllipticCurve curve)) {
                throw new ActionExecutionException("Unsupported ECDHE group for explicit SKE builder: " + group);
            }
            Point point = curve.mult(privateValue, curve.getBasePoint());
            publicKey = PointFormatter.formatToByteArray(
                    group.getGroupParameters(), point, ECPointFormat.UNCOMPRESSED.getFormat());
        }
        message.setPublicKey(publicKey);
        message.setPublicKeyLength(publicKey.length);
        message.setSignatureAndHashAlgorithm(algorithm.getByteValue());

        Chooser chooser = state.getTlsContext(getConnectionAlias()).getChooser();
        message.getKeyExchangeComputations().setClientServerRandom(
                ArrayConverter.concatenate(chooser.getClientRandom(), chooser.getServerRandom()));
        byte[] signatureInput = signatureInput(message);
        new TlsSignatureUtil().computeSignature(
                chooser, algorithm, signatureInput,
                message.getSignatureComputations(algorithm.getSignatureAlgorithm()));
        byte[] signature = message.getSignatureComputations(algorithm.getSignatureAlgorithm())
                .getSignatureBytes().getValue();
        message.setSignature(signature);
        message.setSignatureLength(signature.length);

        ECDHEServerKeyExchangeSerializer serializer =
                message.getSerializer(state.getTlsContext(getConnectionAlias()));
        message.setMessageContent(serializer.serializeHandshakeMessageContent());
        message.setLength(message.getMessageContent().getValue().length);
        message.setCompleteResultingMessage(serializer.serialize());
        container.add(message);
        setExecuted(true);
    }

    private static byte[] signatureInput(ECDHEServerKeyExchangeMessage message) {
        ByteArrayOutputStream parameters = new ByteArrayOutputStream();
        try {
            parameters.write(message.getGroupType().getValue());
            parameters.write(message.getNamedGroup().getValue());
            parameters.write(message.getPublicKeyLength().getValue());
            parameters.write(message.getPublicKey().getValue());
        } catch (IOException e) {
            throw new IllegalStateException("Failed to encode ECDHE parameters", e);
        }
        return ArrayConverter.concatenate(
                message.getKeyExchangeComputations().getClientServerRandom().getValue(),
                parameters.toByteArray());
    }

    @Override public void reset() { setExecuted(false); }
    @Override public boolean executedAsPlanned() { return true; }
}
