package mta.scenario.session;

import de.rub.nds.tlsattacker.core.config.Config;
import de.rub.nds.tlsattacker.core.config.delegate.CertificateDelegate;
import de.rub.nds.tlsattacker.core.connection.AliasedConnection;
import de.rub.nds.tlsattacker.core.connection.OutboundConnection;
import de.rub.nds.tlsattacker.core.constants.*;
import de.rub.nds.tlsattacker.core.constants.AlertDescription;
import de.rub.nds.tlsattacker.core.constants.AlertLevel;
import de.rub.nds.tlsattacker.core.constants.CipherSuite;
import de.rub.nds.tlsattacker.core.constants.CompressionMethod;
import de.rub.nds.tlsattacker.core.constants.HandshakeMessageType;
import de.rub.nds.tlsattacker.core.constants.NamedGroup;
import de.rub.nds.tlsattacker.core.constants.ProtocolMessageType;
import de.rub.nds.tlsattacker.core.constants.ProtocolVersion;
import de.rub.nds.tlsattacker.core.constants.PskKeyExchangeMode;
import de.rub.nds.tlsattacker.core.crypto.MessageDigestCollector;
import de.rub.nds.tlsattacker.core.exceptions.SkipActionException;
import de.rub.nds.tlsattacker.core.protocol.ProtocolMessage;
import de.rub.nds.tlsattacker.core.protocol.message.*;
import de.rub.nds.tlsattacker.core.protocol.message.cert.CertificateEntry;
import de.rub.nds.tlsattacker.core.protocol.message.extension.*;
import de.rub.nds.tlsattacker.core.protocol.message.extension.keyshare.KeyShareEntry;
import de.rub.nds.tlsattacker.core.protocol.message.extension.psk.PskSet;
import de.rub.nds.tlsattacker.core.record.Record;
import de.rub.nds.tlsattacker.core.record.cipher.cryptohelper.KeySet;
import de.rub.nds.tlsattacker.core.http.HttpMessage;
import de.rub.nds.tlsattacker.core.http.HttpResponseMessage;
import de.rub.nds.tlsattacker.core.state.SessionTicket;
import de.rub.nds.tlsattacker.core.state.State;
import de.rub.nds.tlsattacker.core.util.ProviderUtil;
import de.rub.nds.tlsattacker.core.workflow.WorkflowExecutor;
import de.rub.nds.tlsattacker.core.workflow.WorkflowTrace;
import de.rub.nds.tlsattacker.core.workflow.action.*;
import de.rub.nds.tlsattacker.core.workflow.action.custom.*;
import de.rub.nds.tlsattacker.core.workflow.action.custom.extension.*;
import de.rub.nds.tlsattacker.core.workflow.factory.WorkflowConfigurationFactory;
import de.rub.nds.tlsattacker.core.workflow.observation.ExecutionEventEmitter;
import de.rub.nds.tlsattacker.core.workflow.observation.ExecutionEventWorkflowExecutor;
import de.rub.nds.tlsattacker.core.layer.constant.StackConfiguration;
import de.rub.nds.tcp.TcpStreamContainer;
import de.rub.nds.protocol.crypto.ec.Point;
import de.rub.nds.x509attacker.config.X509CertificateConfig;
import de.rub.nds.x509attacker.constants.X509NamedCurve;
import de.rub.nds.x509attacker.constants.X509PublicKeyType;
import de.rub.nds.x509attacker.context.X509Context;
import de.rub.nds.x509attacker.signatureengine.keyparsers.PemUtil;
import de.rub.nds.x509attacker.x509.model.X509Certificate;
import de.rub.nds.x509attacker.x509.model.publickey.PublicKeyContent;
import de.rub.nds.x509attacker.x509.model.publickey.X509EcdhEcdsaPublicKey;
import de.rub.nds.x509attacker.x509.model.publickey.X509RsaPublicKey;
import mta.maude.constant.*;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.pkcs.RSAPrivateKey;
import org.bouncycastle.asn1.sec.ECPrivateKey;
import org.bouncycastle.asn1.x9.X9ObjectIdentifiers;
import org.bouncycastle.util.io.pem.PemObject;
import org.bouncycastle.util.io.pem.PemReader;
import mta.protocol.Protocol;
import mta.protocol.Variable;
import mta.scenario.action.FragmentHandshakeRecordAction;
import mta.scenario.TargetExecutionMetadata;
import mta.scenario.MitmRuntimeConfig;
import mta.scenario.ScenarioExecutionContextHolder;
import mta.scenario.variable.*;

import java.io.File;
import java.io.ByteArrayInputStream;
import java.io.FileReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.math.BigInteger;
import java.security.PrivateKey;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class TLSSession implements Protocol {
    private static final Logger LOGGER = LogManager.getLogger(TLSSession.class);
    private static final int SESSION_ID_BASELINE_SIZE = 32;
    private static final int NEW_SESSION_TICKET_DEFAULT_SIZE = 32;

    protected AliasedConnection connection;
    private WorkflowTrace trace;
    protected String alias;
    private SecureRandom secureRandom;
    private Config config = null;
    private WorkflowExecutor executor = null;
    private State state = null;
    private final X509CertificateConfig mitmServerCertificateConfig;
    private boolean reifyServerCertificateClientHello = false;
    private final String ocspResponseFixtureDirectory;
    private SendAction httpProbeRequest;
    private ReceiveAction httpProbeResponse;
    private String httpProbeAlias;

    public TLSSession(String configPath){
        this(configPath, TargetExecutionMetadata.empty());
    }

    public TLSSession(String configPath, TargetExecutionMetadata targetExecutionMetadata){
        this(configPath, targetExecutionMetadata, null);
    }

    public TLSSession(String configPath, TargetExecutionMetadata targetExecutionMetadata,
                      MitmRuntimeConfig mitmRuntimeConfig){
        ProviderUtil.addBouncyCastleProvider();
        config = Config.createConfig(new File(configPath));
        applyTargetExecutionMetadata(config, targetExecutionMetadata);
        mitmServerCertificateConfig = mitmRuntimeConfig == null
                ? null : loadMitmServerCertificateConfig(mitmRuntimeConfig);
        ocspResponseFixtureDirectory = targetExecutionMetadata == null
                ? "" : targetExecutionMetadata.ocspResponseFixtureDirectory();
        reifyServerCertificateClientHello =
                "Server".equalsIgnoreCase(targetExecutionMetadata.testerTlsRole())
                        && "certificate_to_client_hello".equalsIgnoreCase(
                                targetExecutionMetadata.testerMessageConcretization());
        trace = new WorkflowTrace();

        state = new State();
        state.addWorkflowTrace(trace);
        state.addConfig(config);

        executor = new ExecutionEventWorkflowExecutor(state);
    }

    private static X509CertificateConfig loadMitmServerCertificateConfig(MitmRuntimeConfig runtimeConfig) {
        Path certificatePath = Path.of(runtimeConfig.certificatePath());
        Path privateKeyPath = Path.of(runtimeConfig.privateKeyPath());
        if (!Files.isRegularFile(certificatePath) || !Files.isRegularFile(privateKeyPath)) {
            throw new IllegalArgumentException("MITM certificate and private key files must exist");
        }

        Config identityConfig = Config.createConfig();
        CertificateDelegate certificateDelegate = new CertificateDelegate();
        certificateDelegate.setCertificate(certificatePath.toString());
        certificateDelegate.setKey(privateKeyPath.toString());
        certificateDelegate.applyDelegate(identityConfig);
        X509CertificateConfig leafConfig = identityConfig.getCertificateChainConfig().get(0);

        try (FileInputStream certificateFile = new FileInputStream(certificatePath.toFile())) {
            java.security.cert.X509Certificate certificate =
                    (java.security.cert.X509Certificate) CertificateFactory.getInstance("X.509")
                    .generateCertificate(certificateFile);
            if (certificate.getPublicKey() instanceof RSAPublicKey rsaPublicKey) {
                BigInteger modulus = rsaPublicKey.getModulus();
                BigInteger privateExponent = leafConfig.getRsaPrivateKey();
                if (!modulus.equals(leafConfig.getRsaModulus())
                        || privateExponent == null
                        || !BigInteger.valueOf(42).equals(BigInteger.valueOf(42)
                                .modPow(rsaPublicKey.getPublicExponent(), modulus)
                                .modPow(privateExponent, modulus))) {
                    throw new IllegalArgumentException("MITM RSA certificate and private key do not match");
                }
                leafConfig.setRsaPublicKey(rsaPublicKey.getPublicExponent());
            } else if (certificate.getPublicKey() instanceof ECPublicKey ecPublicKey) {
                if (!matchesEcPrivateKey(privateKeyPath, ecPublicKey)) {
                    throw new IllegalArgumentException("MITM EC certificate and private key do not match");
                }
                leafConfig.setPublicKeyType(X509PublicKeyType.ECDH_ECDSA);
                leafConfig.setEcPublicKey(Point.createPoint(
                        ecPublicKey.getW().getAffineX(), ecPublicKey.getW().getAffineY(),
                        leafConfig.getDefaultSubjectNamedCurve().getParameters()));
            } else {
                throw new IllegalArgumentException("MITM certificate must contain an RSA or EC public key");
            }
            return leafConfig;
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Cannot load MITM certificate", exception);
        }
    }

    private static boolean matchesEcPrivateKey(Path privateKeyPath, ECPublicKey publicKey) throws Exception {
        PrivateKey privateKey = PemUtil.readPrivateKey(privateKeyPath.toFile());
        if (!(privateKey instanceof java.security.interfaces.ECPrivateKey)) {
            return false;
        }
        byte[] challenge = new byte[] {1, 2, 3, 4};
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(privateKey);
        signature.update(challenge);
        byte[] proof = signature.sign();
        signature.initVerify(publicKey);
        signature.update(challenge);
        return signature.verify(proof);
    }

    private void applyTargetExecutionMetadata(Config config, TargetExecutionMetadata metadata) {
        if (metadata == null) {
            return;
        }
        config.setTargetLibraryName(metadata.libraryName());
        config.setTargetLibraryVersion(metadata.libraryVersion());
        config.setTargetLibraryPath(metadata.libraryPath());
        config.setTargetTlsRole(metadata.tlsRole());
        config.setTargetExecutionMode(metadata.executionMode());
        config.setTargetRuntimePlatform(metadata.runtimePlatform());
        config.setTargetDockerImage(metadata.dockerImage());
        config.setTargetBuildProfile(metadata.buildProfile());
        config.setTargetBinaryPath(metadata.binaryPath());
    }

    public void execute(){
        try {
            executor.executeWorkflow();
        } finally {
            reportHttpProbe();
        }
    }

    /** A fixed effect probe, appended after the model-generated Scen without a BehaviorId. */
    public void appendHttpProbe(String connectionAlias) {
        if (connectionAlias == null || connectionAlias.isBlank() || httpProbeResponse != null) {
            throw new IllegalArgumentException("HTTP probe requires one nonempty connection alias");
        }
        // ConnectAction builds each connection's stack at execution time. The probe needs
        // HttpLayer above TLS so its HTTP request becomes encrypted application data.
        config.setDefaultLayerConfiguration(StackConfiguration.HTTPS);
        new WorkflowConfigurationFactory(config).appendHttpMessages(
                new OutboundConnection(connectionAlias), trace);
        List<TlsAction> actions = trace.getTlsActions();
        httpProbeRequest = (SendAction) actions.get(actions.size() - 2);
        httpProbeResponse = (ReceiveAction) actions.get(actions.size() - 1);
        httpProbeAlias = connectionAlias;
    }

    private void reportHttpProbe() {
        if (httpProbeResponse == null) {
            return;
        }
        String statusLine = "";
        String protocol = "";
        boolean received = false;
        List<HttpMessage> messages = httpProbeResponse.getReceivedHttpMessages();
        if (messages != null) {
            for (HttpMessage message : messages) {
                if (message instanceof HttpResponseMessage response) {
                    received = true;
                    if (response.getResponseStatusCode() != null
                            && response.getResponseStatusCode().getValue() != null) {
                        statusLine = response.getResponseStatusCode().getValue();
                    }
                    if (response.getResponseProtocol() != null
                            && response.getResponseProtocol().getValue() != null) {
                        protocol = response.getResponseProtocol().getValue();
                    }
                    break;
                }
            }
        }
        boolean requestSent = httpRequestSentOnWire(httpProbeRequest);
        ExecutionEventEmitter.emit("TESTER", "HTTP_PROBE_RESULT",
                "connectionId", httpProbeAlias,
                "requestSent", requestSent,
                "responseReceived", received,
                "responseProtocol", protocol,
                "responseStatusLine", statusLine,
                "exchangeObserved", requestSent && received && !statusLine.isBlank());
    }

    static boolean httpRequestSentOnWire(SendAction request) {
        if (request == null || !request.isExecuted() || !request.executedAsPlanned()) {
            return false;
        }
        List<TcpStreamContainer> sent = request.getSentTcpStreamContainers();
        return sent != null && sent.stream().anyMatch(container -> container != null
                && container.getData() != null && container.getData().getValue() != null
                && container.getData().getValue().length > 0);
    }

    public void exit() {
        executor.closeConnection();
    }

    @Override
    public void setRandomPrivateKey(String group) {
        byte[] privateKey;
        try{
            privateKey = new byte[32];
            this.secureRandom = SecureRandom.getInstanceStrong();
            this.secureRandom.nextBytes(privateKey);
            config.setDefaultKeySharePrivateKey(NamedGroup.valueOf(group), new BigInteger(privateKey));
        } catch(NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void accept(String alias, String ip, int port){
        AcceptAction action = new AcceptAction(alias);
        if (mitmServerCertificateConfig != null) {
            action.setServerX509CertificateConfig(mitmServerCertificateConfig);
        }
        action.setIp(ip);
        action.setPort(port);
        action.setConnectionTimeOut(300000);
        trace.addTlsAction(action);
        trace.addTlsAction(new ClearDigestAction(alias));
    }

    @Override
    public void connect(String alias, String ip, int port){
        ConnectAction action = new ConnectAction(alias);
        action.setIp(ip);
        action.setPort(port);
        action.setConnectionTimeOut(300000);
        trace.addTlsAction(action);
        trace.addTlsAction(new ClearDigestAction(alias));
    }

    @Override
    public void close(String alias) {
        CloseAction action = new CloseAction(alias);
        trace.addTlsAction(action);
    }

    @Override
    public Variable recv(String alias) {
        List<ProtocolMessage> protocolMessages = new ArrayList<>();
        List<Record> recordMessages = new ArrayList<>();
        trace.addTlsAction(new ReceiveOneAction(alias, recordMessages, protocolMessages));
        return new MessageVariable(recordMessages, protocolMessages);
    }

    @Override
    public void send(String alias, Variable variable) {
        SendAction action;
        if (variable instanceof MessageVariable messageVariable) {
            action = new SendAction(alias, messageVariable.getProtocolMessages());
            action.setConfiguredRecords(messageVariable.getRecordMessages());
        } else if (variable instanceof ProtocolMessageVariable protocolMessageVariable) {
            action = new SendAction(alias, protocolMessageVariable.getValue());
        } else {
            throw new IllegalArgumentException(
                    "send requires a protocol message or record/message variable");
        }
        trace.addTlsAction(action);
    }

    @Override
    public void checkConnection(String alias) {
        CheckConnectionAction action = new CheckConnectionAction(alias);
        trace.addTlsAction(action);
    }

    @Override
    public void changeProtocolVersion(String alias, Variable version) {
        if (version == null || version.getValue() == null || version.getValue().isEmpty()
                || !(version.getValue().get(0) instanceof ProtocolVersion protocolVersion)) {
            throw new IllegalArgumentException("Protocol version must be a TLSProfile protocol-version constant");
        }
        ChangeProtocolVersionAction action = new ChangeProtocolVersionAction(protocolVersion);
        action.setConnectionAlias(alias);
        trace.addTlsAction(action);
    }

    /** Prepare the record state only for a model-selected P5 endpoint send. */
    public void prepareEndpointInjection(String alias, Variable version, Variable suite,
                                         int nonceCounter, boolean protectedRecord) {
        prepareEndpointInjection(alias, version, suite, nonceCounter, protectedRecord,
                Tls12MasterSecretSource.CURRENT);
    }

    /** A P5 TLS 1.2 secret override is explicit and independent of generic nonce generation. */
    public void prepareEndpointInjection(String alias, Variable version, Variable suite,
                                         int nonceCounter, boolean protectedRecord,
                                         Tls12MasterSecretSource masterSecretSource) {
        if (version == null || version.getValue() == null || version.getValue().size() != 1
                || !(version.getValue().get(0) instanceof ProtocolVersion protocolVersion)) {
            throw new IllegalArgumentException("P5 requires one protocol version");
        }
        if (suite == null || suite.getValue() == null || suite.getValue().size() != 1
                || !(suite.getValue().get(0) instanceof CipherSuite cipherSuite)) {
            throw new IllegalArgumentException("P5 requires one cipher suite");
        }
        if (nonceCounter < 0) {
            throw new IllegalArgumentException("P5 nonce counter must be nonnegative");
        }
        if (masterSecretSource == null) {
            throw new IllegalArgumentException("P5 master-secret source is required");
        }
        trace.addTlsAction(new PrepareEndpointInjectionAction(
                alias, protocolVersion, cipherSuite, nonceCounter, protectedRecord,
                masterSecretSource));
    }

    @Override
    public Variable encrypt(String alias, Variable message) {
        MessageVariable messageVariable = (MessageVariable) message;

        EncryptAction action = new EncryptAction(alias);
        action.setRecord((List<Record>)messageVariable.getRecordMessages());
        trace.addTlsAction(action);

        return messageVariable;
    }

    @Override
    public Variable encrypt(String alias, Variable message, Variable tls13InnerPlaintext) {
        MessageVariable messageVariable = (MessageVariable) message;

        EncryptAction action = new EncryptAction(alias);
        action.setRecord((List<Record>) messageVariable.getRecordMessages());
        action.setTls13InnerPlaintextOverride((List<byte[]>) tls13InnerPlaintext.getValue());
        trace.addTlsAction(action);

        return messageVariable;
    }

    @Override
    public Variable encrypt(Variable message, Variable key) {
        MessageVariable messageVariable = (MessageVariable) message;

        EncryptAction action = new EncryptAction(alias);
        action.setRecord((List<Record>)messageVariable.getRecordMessages());
        action.setKeySet((List<KeySet>)key.getValue());
        trace.addTlsAction(action);

        return messageVariable;
    }

    @Override
    public Variable decrypt(String alias, Variable message) {
        MessageVariable messageVariable = (MessageVariable) message;
        return messageVariable;
    }

    @Override
    public Variable decrypt(Variable message, Variable key) {
        MessageVariable messageVariable = (MessageVariable) message;

        DecryptAction action = new DecryptAction(alias);
        action.setRecordMessage((List<Record>)messageVariable.getRecordMessages());
        action.setProtocolMessage((List<ProtocolMessage>)messageVariable.getProtocolMessages());
        action.setKeySet((List<KeySet>)key.getValue());
        trace.addTlsAction(action);

        return messageVariable;
    }

    @Override
    public Variable getCertificate(String pemFilePath) {
        List<CertificateEntry> container = new ArrayList<>();
        try (PemReader pemReader = new PemReader(new FileReader(pemFilePath))) {
            PemObject pemObject;
            while ((pemObject = pemReader.readPemObject()) != null) {
                if (!"CERTIFICATE".equalsIgnoreCase(pemObject.getType())) {
                    throw new IllegalArgumentException("Expected only CERTIFICATE PEM blocks: " + pemFilePath);
                }
                container.add(new CertificateEntry(pemObject.getContent()));
            }
            if (container.isEmpty()) {
                throw new IllegalArgumentException("No certificate in PEM file: " + pemFilePath);
            }
        } catch (Exception E) {
            return null;
        }
        return new CertificateVariable(container);
    }

    /** Read every PEM certificate supplied by a concrete P3 byte binding. */
    private Variable getCertificateFromBytes(Variable pemBytes) {
        if (pemBytes == null || pemBytes.getValue().size() != 1
                || !(pemBytes.getValue().get(0) instanceof byte[] bytes)) {
            throw new IllegalArgumentException("Certificate chain override requires one PEM byte array");
        }
        List<CertificateEntry> entries = new ArrayList<>();
        try (PemReader reader = new PemReader(new InputStreamReader(
                new ByteArrayInputStream(bytes), StandardCharsets.US_ASCII))) {
            PemObject object;
            while ((object = reader.readPemObject()) != null) {
                if (!"CERTIFICATE".equalsIgnoreCase(object.getType())) {
                    throw new IllegalArgumentException("Certificate chain override contains a non-certificate PEM block");
                }
                entries.add(new CertificateEntry(object.getContent()));
            }
        } catch (IOException error) {
            throw new IllegalArgumentException("Cannot read certificate chain override", error);
        }
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("Certificate chain override contains no PEM certificates");
        }
        return new CertificateVariable(entries);
    }

    @Override
    public Variable generateEmptyCertificate() {
        List<CertificateEntry> container = new ArrayList<>();
        return new CertificateVariable(container);
    }

    @Override
    public Variable genCertificatePrivateKey(String privateKeyPath){
        try (PemReader pemReader = new PemReader(new FileReader(privateKeyPath))) {
            PemObject po = pemReader.readPemObject();
            if (po == null) {
                throw new IllegalArgumentException("Empty PEM: " + privateKeyPath);
            }
            String type = po.getType();
            byte[] der = po.getContent();

            List<byte[]> privateKeyContainer = new ArrayList<>();

            if ("PRIVATE KEY".equalsIgnoreCase(type)) {
                addPkcs8PrivateKey(der, privateKeyContainer);
            } else if ("RSA PRIVATE KEY".equalsIgnoreCase(type)) {
                RSAPrivateKey rsa = RSAPrivateKey.getInstance(ASN1Primitive.fromByteArray(der));
                privateKeyContainer.add(rsa.getPrivateExponent().toByteArray());
                privateKeyContainer.add(rsa.getModulus().toByteArray());
            } else if ("EC PRIVATE KEY".equalsIgnoreCase(type)) {
                ECPrivateKey ec = ECPrivateKey.getInstance(ASN1Primitive.fromByteArray(der));
                privateKeyContainer.add(ec.getKey().toByteArray());
            } else {
                throw new IllegalArgumentException("Unsupported PEM type: " + type);
            }
            return new ConstantVariable<byte[]>(privateKeyContainer);

        } catch (Exception e){
            throw new RuntimeException("Could not parse private key from: " + privateKeyPath, e);
        }
    }

    private void addPkcs8PrivateKey(byte[] der, List<byte[]> privateKeyContainer) throws IOException {
        PrivateKeyInfo privateKeyInfo = PrivateKeyInfo.getInstance(ASN1Primitive.fromByteArray(der));
        ASN1ObjectIdentifier algorithm = privateKeyInfo.getPrivateKeyAlgorithm().getAlgorithm();
        ASN1Primitive privateKey = privateKeyInfo.parsePrivateKey().toASN1Primitive();

        if (PKCSObjectIdentifiers.rsaEncryption.equals(algorithm)) {
            RSAPrivateKey rsa = RSAPrivateKey.getInstance(privateKey);
            privateKeyContainer.add(rsa.getPrivateExponent().toByteArray());
            privateKeyContainer.add(rsa.getModulus().toByteArray());
            return;
        }
        if (X9ObjectIdentifiers.id_ecPublicKey.equals(algorithm)) {
            privateKeyContainer.add(ECPrivateKey.getInstance(privateKey).getKey().toByteArray());
            return;
        }
        throw new IllegalArgumentException("Unsupported PKCS#8 private key algorithm: " + algorithm.getId());
    }

    @Override
    public Variable generateRandom(Random random) {
        List<byte[]> container = new ArrayList<>();
        if (random == Random.ZERO_NONCE) {
            container.add(new byte[32]);
        } else if(random == Random.EMPTY){
            container.add(new byte[]{});
        } else if(random == Random.HRR_NONCE){
            container.add(ServerHelloMessage.getHelloRetryRequestRandom());
        } else{
            byte[] randomByte = new byte[32];
            try {
                this.secureRandom = SecureRandom.getInstanceStrong();
                this.secureRandom.nextBytes(randomByte);
            } catch (NoSuchAlgorithmException e) {
            }
            container.add(randomByte);
        }
        return new ConstantVariable<byte[]>(container);
    }

    @Override
    public Variable generatePreMasterSecret(Variable protocolVersion, Random nonce) {
        if (protocolVersion == null || protocolVersion.getValue() == null
                || protocolVersion.getValue().isEmpty()
                || !(protocolVersion.getValue().get(0) instanceof ProtocolVersion version)) {
            throw new IllegalArgumentException("A negotiated TLS protocol version is required");
        }

        List<byte[]> container = new ArrayList<>();
        container.add(materializePreMasterSecret(version, nonce));
        return new ConstantVariable<>(container);
    }

    @Override
    public Variable generatePreMasterSecret(Variable protocolVersion, Variable nonce) {
        if (protocolVersion == null || protocolVersion.getValue() == null
                || protocolVersion.getValue().isEmpty()
                || !(protocolVersion.getValue().get(0) instanceof ProtocolVersion version)
                || nonce == null || nonce.getValue() == null || nonce.getValue().isEmpty()
                || !(nonce.getValue().get(0) instanceof byte[] nonceBytes)
                || nonceBytes.length == 0) {
            throw new IllegalArgumentException("A TLS version and materialized nonce are required");
        }
        byte[] preMasterSecret = new byte[48];
        boolean zeroNonce = true;
        for (byte value : nonceBytes) {
            zeroNonce &= value == 0;
        }
        if (!zeroNonce) {
            byte[] versionBytes = version.getValue();
            if (versionBytes.length != 2) {
                throw new IllegalArgumentException("TLS protocol version must be two bytes");
            }
            System.arraycopy(versionBytes, 0, preMasterSecret, 0, 2);
            try {
                byte[] expanded = java.security.MessageDigest.getInstance("SHA-512")
                        .digest(nonceBytes);
                System.arraycopy(expanded, 0, preMasterSecret, 2, 46);
            } catch (NoSuchAlgorithmException error) {
                throw new IllegalStateException("SHA-512 is required for nonce expansion", error);
            }
        }
        return new ConstantVariable<>(java.util.List.of(preMasterSecret));
    }

    static byte[] materializePreMasterSecret(ProtocolVersion version, Random nonce) {
        if (version == null || nonce == null) {
            throw new IllegalArgumentException("Protocol version and nonce mode are required");
        }
        byte[] preMasterSecret = new byte[48];
        if (nonce == Random.ZERO_NONCE) {
            // This scenario explicitly models a raw all-zero PMS, including its version bytes.
        } else if (nonce == Random.NONCE) {
            byte[] versionBytes = version.getValue();
            if (versionBytes.length != 2) {
                throw new IllegalArgumentException("TLS protocol version must be two bytes");
            }
            System.arraycopy(versionBytes, 0, preMasterSecret, 0, versionBytes.length);
            byte[] randomPart = new byte[preMasterSecret.length - versionBytes.length];
            SecureRandom randomGenerator;
            try {
                randomGenerator = SecureRandom.getInstanceStrong();
            } catch (NoSuchAlgorithmException e) {
                randomGenerator = new SecureRandom();
            }
            randomGenerator.nextBytes(randomPart);
            System.arraycopy(randomPart, 0, preMasterSecret, versionBytes.length, randomPart.length);
        } else {
            throw new IllegalArgumentException(
                    "Premaster-secret generation supports only nonce and zeroNonce");
        }
        return preMasterSecret;
    }

    @Override
    public Variable earlyDataPayload() {
        List<byte[]> container = new ArrayList<>();
        container.add(new byte[] {(byte) 0x00});
        return new ConstantVariable<>(container);
    }

    @Override
    public Variable generateTicket(Variable nonce) {
        return generateTicket(constant(NEW_SESSION_TICKET_DEFAULT_SIZE), nonce);
    }

    @Override
    public Variable generateTicket(Variable ticketSize, Variable nonce) {
        List<SessionTicket> container = new ArrayList<>();

        SessionTicket sessionTicket = new SessionTicket();

        sessionTicket.setTicketNonce((byte[]) nonce.getValue().get(0));
        sessionTicket.setTicketNonceLength(sessionTicket.getTicketNonce().getValue().length);

        int identitySize = RawFieldBytes.unsigned(ticketSize.getValue(), 2,
                "NewSessionTicket identity size");

        SecureRandom rnd = new SecureRandom();
        byte[] identity = new byte[identitySize];
        rnd.nextBytes(identity);
        sessionTicket.setIdentity(identity);
        sessionTicket.setIdentityLength(identity.length);

        byte[] ticketAgeAdd = new byte[4];
        rnd.nextBytes(ticketAgeAdd);
        sessionTicket.setTicketAgeAdd(ticketAgeAdd);

        container.add(sessionTicket);

        return new ConstantVariable<SessionTicket>(container);
    }

    @Override
    public Variable generatePSK(String alias, Variable ticket) {
        List<PskSet> container = new ArrayList<>();

        GeneratePSKAction action = new GeneratePSKAction(alias, container);
        action.setSessionTicket((List<SessionTicket>) ticket.getValue());
        trace.addTlsAction(action);

        return new ConstantVariable<PskSet>(container);
    }

    @Override
    public void setTicketAgeMillis(String alias, Variable ticket, Variable ageMillis) {
        if (ticket == null || ticket.getValue() == null) {
            throw new IllegalArgumentException("Session ticket must be provided");
        }
        if (ageMillis == null || ageMillis.getValue() == null || ageMillis.getValue().isEmpty()) {
            throw new IllegalArgumentException("Ticket age in milliseconds must be provided");
        }
        Object value = ageMillis.getValue().get(0);
        if (!(value instanceof Number)) {
            throw new IllegalArgumentException("Ticket age in milliseconds must be numeric");
        }
        long millis = ((Number) value).longValue();
        if (millis < 0) {
            throw new IllegalArgumentException("Ticket age in milliseconds must not be negative");
        }

        SetTicketAgeMillisAction action = new SetTicketAgeMillisAction(alias);
        action.setSessionTickets((List<SessionTicket>) ticket.getValue());
        action.setTicketAgeMillis(millis);
        trace.addTlsAction(action);
    }

    @Override
    public void setCertificateEcPrivateKey(String keyPath, String namedCurve){
        try{
            PemReader pemReader = new PemReader(new FileReader(keyPath));
            byte[] derBytes = pemReader.readPemObject().getContent();
            X509CertificateConfig x509CertificateConfig = new X509CertificateConfig();
            x509CertificateConfig.setEcPrivateKey(new BigInteger(derBytes));
            x509CertificateConfig.setDefaultSubjectNamedCurve(X509NamedCurve.valueOf(namedCurve));
            X509Context x509Context = new X509Context(x509CertificateConfig);

        } catch (Exception e){
        }
    }

    @Override
    public void assertEqual(Variable var1, Variable var2) {
        AssertEqualAction<?> action = new AssertEqualAction<>(var1::getValue, var2::getValue);
        trace.addTlsAction(action);
    }

    @Override
    public Variable constant(int n) {
        List<Integer> container = new ArrayList<>();
        container.add(n);
        return new ConstantVariable<Integer>(container);
    }

    @Override
    public Variable constant(boolean value) {
        return new ConstantVariable<>(List.of(value));
    }

    @Override
    public Variable bytes(int... values) {
        if (values == null || values.length > 0xFFFF) {
            throw new IllegalArgumentException("Byte sequence length must be between 0 and 65535");
        }
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            if (values[i] < 0 || values[i] > 0xFF) {
                throw new IllegalArgumentException("Byte value must be between 0 and 255: " + values[i]);
            }
            result[i] = (byte) values[i];
        }
        return new ConstantVariable<>(List.of(result));
    }

    @Override
    public Variable bytesFromHex(String literal) {
        return new ConstantVariable<>(List.of(parseHexBytes(literal)));
    }

    public static byte[] parseHexBytes(String literal) {
        if (literal == null || !literal.matches("0[xX][0-9a-fA-F]+")) {
            throw new IllegalArgumentException("Expected hexadecimal bytes in 0x... form");
        }
        String hex = literal.substring(2);
        if ((hex.length() & 1) != 0) {
            throw new IllegalArgumentException("Hexadecimal bytes must have an even number of digits: " + literal);
        }
        int size = hex.length() / 2;
        if (size > 0xFFFF) {
            throw new IllegalArgumentException("Byte sequence length must be at most 65535: " + size);
        }
        byte[] result = new byte[size];
        for (int i = 0; i < size; i++) {
            result[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return result;
    }

    /** Resolve an opaque scen reference from the DSL bindings loaded for this run. */
    public Variable byteRef(String id, boolean invalid) {
        return new ConstantVariable<>(List.of(ScenarioExecutionContextHolder.resolveBytes(id, invalid)));
    }

    /** Preserve ordered semantic constants and raw references until the action executes. */
    public Variable wireValueList(Variable... values) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException("wireValueList requires at least one value");
        }
        for (Variable value : values) {
            if (value == null || value.getValue() == null) {
                throw new IllegalArgumentException("Mixed c[...] contains a missing variable");
            }
        }
        List<Object> ordered = new AbstractList<>() {
            @Override
            public Object get(int index) {
                if (index < 0) {
                    throw new IndexOutOfBoundsException(index);
                }
                for (Variable value : values) {
                    List<?> part = value.getValue();
                    if (part == null) {
                        throw new IllegalStateException("Mixed c[...] variable has no values");
                    }
                    if (index < part.size()) {
                        return part.get(index);
                    }
                    index -= part.size();
                }
                throw new IndexOutOfBoundsException(index);
            }

            @Override
            public int size() {
                int size = 0;
                for (Variable value : values) {
                    List<?> part = value.getValue();
                    if (part == null) {
                        throw new IllegalStateException("Mixed c[...] variable has no values");
                    }
                    size += part.size();
                }
                return size;
            }
        };
        return () -> ordered;
    }

    /** A raw declared-length reference must encode exactly its own wire field width. */
    private static List<Integer> integerField(Variable value, int width, String field) {
        if (value == null || value.getValue() == null) {
            throw new IllegalArgumentException(field + " is missing");
        }
        List<?> items = value.getValue();
        if (items.size() == 1 && items.get(0) instanceof byte[] raw) {
            if (raw.length != width || width < 1 || width > 3) {
                throw new IllegalArgumentException(field + " requires exactly " + width + " encoded bytes");
            }
            int number = 0;
            for (byte octet : raw) {
                number = (number << 8) | (octet & 0xff);
            }
            return List.of(number);
        }
        for (Object item : items) {
            if (!(item instanceof Integer)) {
                throw new IllegalArgumentException(field + " expects integer values or one byteRef");
            }
        }
        return (List<Integer>) items;
    }

    @Override
    public Variable sessionId(int size) {
        if (size < 0 || size > 255) {
            throw new IllegalArgumentException("SessionID payload size must be between 0 and 255 bytes");
        }
        byte[] sessionId = new byte[size];
        new SecureRandom().nextBytes(sessionId);
        return new ConstantVariable<>(List.of(sessionId));
    }

    @Override
    public Variable sessionId(mta.maude.constant.MessageSize size) {
        if (size == null) {
            throw new IllegalArgumentException("SessionID size category must not be null");
        }
        int resolvedSize = switch (size) {
            case VALID -> SESSION_ID_BASELINE_SIZE;
            case SMALLER -> SESSION_ID_BASELINE_SIZE - 1;
            case LARGER -> SESSION_ID_BASELINE_SIZE + 1;
            case MINSIZE -> 0;
            case MAXSIZE -> 255;
        };
        return sessionId(resolvedSize);
    }

    @Override
    public Variable sessionIdSize(int size) {
        if (size < 0 || size > 255) {
            throw new IllegalArgumentException("SessionID length field must be between 0 and 255");
        }
        return constant(size);
    }

    @Override
    public Variable constant(mta.maude.constant.ProtocolMessageType msgType) {
        List<ProtocolMessageType> container = new ArrayList<>();
        container.add(msgType.transform());
        return new ConstantVariable<ProtocolMessageType>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.ProtocolVersion version) {
        // UNKNOWN is a raw record-layer value, not a negotiated TLS version in TLS-Attacker's enum.
        if (version == mta.maude.constant.ProtocolVersion.UNKNOWN) {
            return new ConstantVariable<>(List.of(version.recordVersionBytes()));
        }
        List<ProtocolVersion> container = new ArrayList<>();
        container.add(version.transform());
        return new ConstantVariable<ProtocolVersion>(container);
    }

    /** Build an ordered protocol-version list for extensions that accept multiple versions. */
    public Variable constant(mta.maude.constant.ProtocolVersion... versions) {
        List<ProtocolVersion> container = new ArrayList<>();
        for (mta.maude.constant.ProtocolVersion version : versions) {
            if (version == mta.maude.constant.ProtocolVersion.UNKNOWN) {
                throw new IllegalArgumentException("UNKNOWN is a record-layer version, not a supported TLS version");
            }
            container.add(version.transform());
        }
        return new ConstantVariable<ProtocolVersion>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.HandshakeMessageType msgType) {
        List<HandshakeMessageType> container = new ArrayList<>();
        container.add(msgType.transform());
        return new ConstantVariable<HandshakeMessageType>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.CipherSuite... ciphers) {
        List<CipherSuite> container = new ArrayList<>();
        for(mta.maude.constant.CipherSuite cipher: ciphers){
            container.add(cipher.transform());
        }
        return new ConstantVariable<CipherSuite>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.CompressionMethod... methods) {
        if (java.util.Arrays.asList(methods).contains(mta.maude.constant.CompressionMethod.INVALID_COMPRESSION)) {
            byte[] compressionBytes = new byte[methods.length];
            for (int index = 0; index < methods.length; index++) {
                compressionBytes[index] = methods[index].wireValue();
            }
            return new ConstantVariable<byte[]>(List.of(compressionBytes));
        }

        List<CompressionMethod> container = new ArrayList<>();
        for(mta.maude.constant.CompressionMethod method : methods){
            container.add(method.transform());
        }
        return new ConstantVariable<CompressionMethod>(container);
    }

    @Override
    public Variable constant(MessageSize size) {
        List<Integer> container = new ArrayList<>();
        switch(size){
            case VALID -> container.add(1);
            case SMALLER -> container.add(2);
            case LARGER -> container.add(3);
            case MINSIZE -> container.add(4);
            case MAXSIZE -> container.add(5);
        }
        return new ConstantVariable<Integer>(container);
    }

    @Override
    public Variable constant(ClientKeyExchangeField field) {
        if (field == null) {
            throw new IllegalArgumentException("ClientKeyExchange field must not be null");
        }
        return new ConstantVariable<>(List.of(field));
    }

    @Override
    public Variable constant(mta.maude.constant.AlertLevel level) {
        List<AlertLevel> container = new ArrayList<>();
        container.add(level.transform());
        return new ConstantVariable<AlertLevel>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.AlertDescription description) {
        List<AlertDescription> container = new ArrayList<>();
        container.add(description.transform());
        return new ConstantVariable<AlertDescription>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.NamedGroup... groups) {
        List<NamedGroup> container = new ArrayList<>();
        for(mta.maude.constant.NamedGroup group: groups){
            container.add(group.transform());
        }
        return new ConstantVariable<NamedGroup>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.ECPointFormat... formats) {
        List<de.rub.nds.tlsattacker.core.constants.ECPointFormat> container = new ArrayList<>();
        for (mta.maude.constant.ECPointFormat format : formats) {
            container.add(format.transform());
        }
        return new ConstantVariable<>(container);
    }

    @Override
    public Variable constant(CurveType curveType){
        List<EllipticCurveType> container = new ArrayList<>();
        container.add(curveType.transform());
        return new ConstantVariable<>(container);
    }

    @Override
    public Variable constant(SignatureAlgorithm... signatureAlgorithms) {
        List<SignatureAndHashAlgorithm> container = new ArrayList<>();
        for(SignatureAlgorithm signatureAlgorithm : signatureAlgorithms){
            container.add(signatureAlgorithm.transform());
        }
        return new ConstantVariable<SignatureAndHashAlgorithm>(container);
    }

    @Override
    public Variable constant(SupportedVersion... supportedVersions) {
        List<ProtocolVersion> container = new ArrayList<>();
        for(SupportedVersion version : supportedVersions){
            container.add(version.transform());
        }
        return new ConstantVariable<ProtocolVersion>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.PskKeyExchangeMode... pskKeyExchangeModes) {
        List<PskKeyExchangeMode> container = new ArrayList<>();
        for(mta.maude.constant.PskKeyExchangeMode pskKeyExchangeMode: pskKeyExchangeModes){
            container.add(pskKeyExchangeMode.transform());
        }
        return new ConstantVariable<PskKeyExchangeMode>(container);
    }

    @Override
    public Variable constant(mta.maude.constant.CertificateType... certificateType) {
        List<ClientCertificateType> container = new ArrayList<>();
        for(mta.maude.constant.CertificateType type: certificateType){
            container.add(type.transform());
        }
        return new ConstantVariable<>(container);
    }

    @Override
    public Variable constant(OidFilterSpec... filters) {
        return new ConstantVariable<>(List.of(filters));
    }

    @Override
    public Variable constant(OcspResponseSpec... responses) {
        return new ConstantVariable<>(List.of(responses));
    }

    @Override
    public Variable constant(mta.maude.constant.PaddingPattern pattern) {
        if (pattern == null) {
            throw new IllegalArgumentException("Padding pattern must not be null");
        }
        return new ConstantVariable<>(List.of(pattern));
    }

    @Override
    public Variable getContentType(Variable msg){
        MessageVariable messageVariable = (MessageVariable) msg;
        List<ProtocolMessageType> container = new ArrayList<>();
        FieldAction action = new FieldAction<ProtocolMessageType>(container,
                () -> {
                    if(!((MessageVariable) msg).getRecordMessages().isEmpty()){
                        Record record = ((MessageVariable) msg).getRecordMessages().get(0);
                        return record.getContentMessageType();
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<ProtocolMessageType>(container);
    }

    @Override
    public Variable getRecordVersion(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<ProtocolVersion> container = new ArrayList<>();
        FieldAction action = new FieldAction<ProtocolVersion>(container,
                () -> {
                    if(!((MessageVariable) msg).getRecordMessages().isEmpty()){
                        Record record = ((MessageVariable) msg).getRecordMessages().get(0);
                        return ProtocolVersion.getProtocolVersion(record.getProtocolVersion().getValue());
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<ProtocolVersion>(container);
    }

    @Override
    public Variable getHandshakeMessageType(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<HandshakeMessageType> container = new ArrayList<>();
        FieldAction action = new FieldAction<HandshakeMessageType>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        if (((MessageVariable) msg).getProtocolMessages().get(0) instanceof HandshakeMessage){
                            HandshakeMessage handshakeMessage = (HandshakeMessage) ((MessageVariable) msg).getProtocolMessages().get(0);
                            return handshakeMessage.getHandshakeMessageType();
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<HandshakeMessageType>(container);
    }

    @Override
    public Variable getProtocolVersion(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<ProtocolVersion> container = new ArrayList<>();
        FieldAction action = new FieldAction<ProtocolVersion>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof ClientHelloMessage){
                            return ProtocolVersion.getProtocolVersion(((ClientHelloMessage) message).getProtocolVersion().getValue());
                        }
                        else if (message instanceof ServerHelloMessage){
                            return ProtocolVersion.getProtocolVersion(((ServerHelloMessage) message).getProtocolVersion().getValue());
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<ProtocolVersion>(container);
    }

    @Override
    public Variable getCipherSuite(Variable msg, int idx) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<CipherSuite> container = new ArrayList<>();
        FieldAction action = new FieldAction<CipherSuite>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof ClientHelloMessage){
                            ClientHelloMessage clientHelloMessage = (ClientHelloMessage) message;
                            byte[] cipherSuites = clientHelloMessage.getCipherSuites().getValue();
                            return CipherSuite.getCipherSuite(extractPair(cipherSuites, idx - 1));
                        } else if (message instanceof ServerHelloMessage){
                            ServerHelloMessage serverHelloMessage = (ServerHelloMessage) message;
                            return CipherSuite.getCipherSuite(serverHelloMessage.getSelectedCipherSuite().getValue());
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<CipherSuite>(container);
    }

    private byte[] extractPair(byte[] input, int n) {
        if (input == null)
            throw new IllegalArgumentException("Input byte array cannot be null.");
        int start = 2 * n;
        if (start < 0 || start + 1 >= input.length) {
            throw new IndexOutOfBoundsException("Requested pair exceeds byte array bounds.");
        }
        return new byte[] { input[start], input[start + 1] };
    }

    private <T extends ExtensionMessage> T getHelloExtension(ProtocolMessage message, Class<T> extensionClass) {
        if (!(message instanceof HelloMessage)) {
            return null;
        }
        return ((HelloMessage) message).getExtension(extensionClass);
    }

    @Override
    public Variable getRandom(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<byte[]> container = new ArrayList<>();
        FieldAction action = new FieldAction<byte[]>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof ClientHelloMessage){
                            ClientHelloMessage clientHelloMessage = (ClientHelloMessage) message;
                            return clientHelloMessage.getRandom().getValue();
                        } else if (message instanceof ServerHelloMessage){
                            ServerHelloMessage serverHelloMessage = (ServerHelloMessage) message;
                            return serverHelloMessage.getRandom().getValue();
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<byte[]>(container);
    }

    @Override
    public Variable getSessionId(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<byte[]> container = new ArrayList<>();
        FieldAction action = new FieldAction<byte[]>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof ClientHelloMessage){
                            ClientHelloMessage clientHelloMessage = (ClientHelloMessage) message;
                            return clientHelloMessage.getSessionId().getValue();
                        } else if (message instanceof ServerHelloMessage){
                            ServerHelloMessage serverHelloMessage = (ServerHelloMessage) message;
                            return serverHelloMessage.getSessionId().getValue();
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<byte[]>(container);
    }

    @Override
    public Variable getCompressionMethod(Variable msg, int idx) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<CompressionMethod> container = new ArrayList<>();
        FieldAction action = new FieldAction<CompressionMethod>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof ClientHelloMessage){
                            ClientHelloMessage clientHelloMessage = (ClientHelloMessage) message;
                            return CompressionMethod.getCompressionMethod(clientHelloMessage.getCompressions().getValue()[0]);
                        } else if (message instanceof ServerHelloMessage){
                            ServerHelloMessage serverHelloMessage = (ServerHelloMessage) message;
                            return CompressionMethod.getCompressionMethod(serverHelloMessage.getSelectedCompressionMethod().getValue());
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<CompressionMethod>(container);
    }

    @Override
    public Variable getCertificate(Variable msg){
        if (!(msg instanceof MessageVariable)) {
            return getCertificateFromBytes(msg);
        }
        MessageVariable messageVariable = (MessageVariable) msg;
        List<CertificateEntry> container = new ArrayList<>();
        FieldAction action = new FieldAction<CertificateEntry>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof CertificateMessage){
                            return ((CertificateMessage) message).getCertificateEntryList().get(0);
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new CertificateVariable(container);
    }

    @Override
    public Variable getCertificateContext(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<byte[]> container = new ArrayList<>();
        FieldAction action = new FieldAction<byte[]>(container,
            () -> {
                if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                    ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                    if(message instanceof CertificateMessage){
                        return ((CertificateMessage) message).getRequestContext().getValue();
                    }
                    if(message instanceof CertificateRequestMessage){
                        return ((CertificateRequestMessage) message).getCertificateRequestContext().getValue();
                    }
                }
                return null;
            });
        trace.addTlsAction(action);
        return new ConstantVariable<byte[]>(container);
    }

    @Override
    public Variable getPublicKeyFromCertificate(Variable msg) {
        CertificateVariable certificateVariable = (CertificateVariable) msg;
        List<PublicKeyContent> container = new ArrayList<>();
        FieldAction action = new FieldAction<PublicKeyContent>(container,
                () -> {
                    CertificateEntry entry = certificateVariable.getValue().get(0);
                    X509Certificate certificate = entry.getX509certificate();
                    PublicKeyContent publicKey = certificate.getPublicKey();
                    if(publicKey instanceof X509EcdhEcdsaPublicKey){
                        return publicKey;
                    } else if (publicKey instanceof X509RsaPublicKey) {
                       return publicKey;
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<PublicKeyContent>(container);
    }

    @Override
    public Variable getAlertLevel(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<AlertLevel> container = new ArrayList<>();
        FieldAction action = new FieldAction<AlertLevel>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof AlertMessage){
                            AlertMessage alertMessage = (AlertMessage) message;
                            return AlertLevel.getAlertLevel(alertMessage.getLevel().getValue());
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<AlertLevel>(container);
    }

    @Override
    public Variable getAlertDescription(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<AlertDescription> container = new ArrayList<>();
        FieldAction action = new FieldAction<AlertDescription>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof AlertMessage){
                            AlertMessage alertMessage = (AlertMessage) message;
                            return AlertDescription.getAlertDescription(alertMessage.getDescription().getValue());
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<AlertDescription>(container);
    }

    @Override
    public Variable getEarlyDataAccepted(Variable msg) {
        List<Boolean> container = new ArrayList<>();
        FieldAction<Boolean> action = new FieldAction<>(container, () -> {
            if (msg instanceof MessageVariable messageVariable
                    && !messageVariable.getProtocolMessages().isEmpty()) {
                ProtocolMessage message = messageVariable.getProtocolMessages().get(0);
                if (message instanceof EncryptedExtensionsMessage encryptedExtensions) {
                    return encryptedExtensions.getExtension(EarlyDataExtensionMessage.class) != null;
                }
            }
            return false;
        });
        trace.addTlsAction(action);
        return new ConstantVariable<Boolean>(container);
    }

    @Override
    public Variable getSupportedVersion(Variable msg, int idx) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<ProtocolVersion> container = new ArrayList<>();
        FieldAction action = new FieldAction<ProtocolVersion>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        SupportedVersionsExtensionMessage svExtMsg =
                                getHelloExtension(message, SupportedVersionsExtensionMessage.class);
                        if(svExtMsg != null && svExtMsg.getSupportedVersions() != null && idx > 0){
                            byte[] versions = svExtMsg.getSupportedVersions().getValue();
                            if (versions != null) {
                                try {
                                    return ProtocolVersion.getProtocolVersion(extractPair(versions, idx - 1 ));
                                } catch (IndexOutOfBoundsException ex) {
                                    return null;
                                }
                            }
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<ProtocolVersion>(container);
    }

    @Override
    public Variable getAuthenticationAlgorithm(Variable msg, int idx) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<SignatureAndHashAlgorithm> container = new ArrayList<>();
        FieldAction action = new FieldAction<SignatureAndHashAlgorithm>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        SignatureAndHashAlgorithmsExtensionMessage sahExtMsg =
                                getHelloExtension(message, SignatureAndHashAlgorithmsExtensionMessage.class);
                        if(sahExtMsg != null && sahExtMsg.getSignatureAndHashAlgorithms() != null && idx > 0){
                            byte[] signatureAlgorithms = sahExtMsg.getSignatureAndHashAlgorithms().getValue();
                            if (signatureAlgorithms != null) {
                                try {
                                    return SignatureAndHashAlgorithm.getSignatureAndHashAlgorithm(extractPair(signatureAlgorithms, idx - 1 ));
                                } catch (IndexOutOfBoundsException ex) {
                                    return null;
                                }
                            }
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<SignatureAndHashAlgorithm>(container);
    }

    @Override
    public Variable getNamedGroup(Variable msg, int idx) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<NamedGroup> container = new ArrayList<>();
        FieldAction action = new FieldAction<NamedGroup>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        EllipticCurvesExtensionMessage ecExtMsg =
                                getHelloExtension(message, EllipticCurvesExtensionMessage.class);
                        if(ecExtMsg != null && ecExtMsg.getSupportedGroups() != null && idx > 0){
                            byte[] namedGroups = ecExtMsg.getSupportedGroups().getValue();
                            if (namedGroups != null) {
                                try {
                                    return NamedGroup.getNamedGroup(extractPair(namedGroups, idx - 1 ));
                                } catch (IndexOutOfBoundsException ex) {
                                    return null;
                                }
                            }
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<NamedGroup>(container);
    }

    @Override
    public Variable getKeyShareEntry(Variable msg, int idx) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<List<KeyShareEntry>> container = new ArrayList<>();
        FieldAction action = new FieldAction<List<KeyShareEntry>>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        KeyShareExtensionMessage keyShareExtensionMessage =
                                getHelloExtension(message, KeyShareExtensionMessage.class);
                        if(keyShareExtensionMessage != null && keyShareExtensionMessage.getKeyShareList() != null
                                && idx > 0 && idx <= keyShareExtensionMessage.getKeyShareList().size()){
                            return keyShareExtensionMessage.getKeyShareList().subList(idx-1, idx);
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<List<KeyShareEntry>>(container);
    }

    @Override
    public Variable getPskExchangeMode(Variable msg, int idx) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<PskKeyExchangeMode> container = new ArrayList<>();
        FieldAction action = new FieldAction<PskKeyExchangeMode>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        PSKKeyExchangeModesExtensionMessage pskExtMsg =
                                getHelloExtension(message, PSKKeyExchangeModesExtensionMessage.class);
                        if(pskExtMsg != null && pskExtMsg.getKeyExchangeModesListBytes() != null
                                && pskExtMsg.getKeyExchangeModesListBytes().getValue() != null && idx > 0){
                            byte[] pskExchangeModes = pskExtMsg.getKeyExchangeModesListBytes().getValue();
                            List<PskKeyExchangeMode> exchangeModes = PskKeyExchangeMode.getExchangeModes(pskExchangeModes);
                            if (exchangeModes != null && idx <= exchangeModes.size()) {
                                return exchangeModes.get(idx-1);
                            }
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<PskKeyExchangeMode>(container);
    }

    @Override
    public Variable getKeyShareNamedGroup(Variable keyShares){
        ConstantVariable<List<KeyShareEntry>> fieldVariable = (ConstantVariable<List<KeyShareEntry>>) keyShares;
        List<NamedGroup> container = new ArrayList<>();
        FieldAction action = new FieldAction<NamedGroup>(container,
                ()->{
                    if(fieldVariable != null && fieldVariable.getValue() != null && !(fieldVariable.getValue().isEmpty())){
                        List<KeyShareEntry> entryList = fieldVariable.getValue().get(0);
                        if (entryList != null && !entryList.isEmpty()){
                            return entryList.get(0).getGroupConfig();
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<NamedGroup>(container);
    }

    @Override
    public Variable getPublicKeyFromKeyShare(Variable msg) {
        ConstantVariable fieldVariable = (ConstantVariable) msg;
        List<byte[]> container = new ArrayList<>();
        FieldAction action = new FieldAction<byte[]>(container,
                ()-> {
                    List<List<KeyShareEntry>> fieldVariableValue =
                            fieldVariable == null ? null : (List<List<KeyShareEntry>>) fieldVariable.getValue();
                    if (fieldVariableValue != null && !fieldVariableValue.isEmpty()) {
                        List<KeyShareEntry> entryList = fieldVariableValue.get(0);
                        if (entryList != null && !entryList.isEmpty()) {
                            KeyShareEntry entry = entryList.get(0);
                            if (entry != null && entry.getPublicKey() != null) {
                                return entry.getPublicKey().getValue();
                            }
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<byte[]>(container);
    }

    @Override
    public Variable getHandshakeBody(Variable msg){
        MessageVariable messageVariable = (MessageVariable) msg;
        List<ProtocolMessage> container = new ArrayList<>();
        FieldAction action = new FieldAction<ProtocolMessage>(container,
                () -> messageVariable.getProtocolMessages().get(0));
        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable getRSAPreMasterSecret(String alias, Variable msg){
        List<byte[]> container = new ArrayList<>();

        MessageVariable messageVariable = (MessageVariable) msg;

        GetPreMasterSecretAction getMasterSecretAction = new GetPreMasterSecretAction(alias, container);
        getMasterSecretAction.setMessage_container(messageVariable.getProtocolMessages());
        trace.addTlsAction(getMasterSecretAction);

        return new ConstantVariable<byte[]>(container);
    }

    @Override
    public Variable getTicket(Variable msg) {
        MessageVariable messageVariable = (MessageVariable) msg;
        List<SessionTicket> container = new ArrayList<>();
        FieldAction action = new FieldAction<SessionTicket>(container,
                () -> {
                    if(!((MessageVariable) msg).getProtocolMessages().isEmpty()){
                        ProtocolMessage message = ((MessageVariable) msg).getProtocolMessages().get(0);
                        if(message instanceof NewSessionTicketMessage){
                            NewSessionTicketMessage sessionTicketMessage = (NewSessionTicketMessage) message;
                            return sessionTicketMessage.getTicket();
                        }
                    }
                    return null;
                });
        trace.addTlsAction(action);
        return new ConstantVariable<SessionTicket>(container);
    }

    @Override
    public Variable buildRecord(String alias, Variable content_type, Variable record_version, Variable record_len, Variable... messages) {
        List<Record> container = new ArrayList<>();
        List<List<ProtocolMessage>> messageSources = new ArrayList<>();
        for (Variable message : messages) {
            messageSources.add((List<ProtocolMessage>) message.getValue());
        }
        List<ProtocolMessage> protocolMessages = messageSources.size() == 1
                ? messageSources.get(0) : new ArrayList<>();

        BuildRecordAction action = new BuildRecordAction(alias, container);
        action.setProtocolMessageType(content_type.getValue());
        action.setProtocolVersion(record_version.getValue());
        action.setProtocolMessageLength(record_len.getValue());
        action.setProtocolMessage(protocolMessages);
        if (messageSources.size() > 1) {
            action.setProtocolMessageSources(messageSources);
        }

        trace.addTlsAction(action);

        return new MessageVariable(container, protocolMessages);
    }

    @Override
    public Variable splitHandshakeRecord(String alias, Variable record, int splitOffset) {
        MessageVariable message = (MessageVariable) record;
        trace.addTlsAction(new SplitHandshakeRecordAction(
                alias, message.getRecordMessages(), splitOffset));
        return message;
    }

    @Override
    public Variable fragmentHandshakeRecord(String alias, Variable record, int maxFragmentLength) {
        MessageVariable message = (MessageVariable) record;
        trace.addTlsAction(new FragmentHandshakeRecordAction(
                alias, message.getRecordMessages(), maxFragmentLength));
        return message;
    }
    @Override
    public Variable buildClientHello_old(String alias, Variable handshake_type, Variable versions, Variable ciphers_len, Variable ciphers, Variable random, Variable sessionIdLen, Variable sessionId, Variable compression_len, Variable methods){
        return buildClientHelloInternal(alias, handshake_type, versions, ciphers_len, ciphers, random,
                sessionId, sessionIdLen, true, compression_len, methods);
    }

    @Override
    public Variable buildClientHello(String alias, Variable handshake_type, Variable versions, Variable ciphers_len, Variable ciphers, Variable random, Variable sessionId, Variable sessionIdSize, Variable compression_len, Variable methods){
        return buildClientHelloInternal(alias, handshake_type, versions, ciphers_len, ciphers, random,
                sessionId, sessionIdSize, false, compression_len, methods);
    }

    private Variable buildClientHelloInternal(String alias, Variable handshake_type, Variable versions, Variable ciphers_len, Variable ciphers, Variable random, Variable sessionId, Variable sessionIdLength, boolean legacySessionIdLength, Variable compression_len, Variable methods){
        List<ProtocolMessage> container = new ArrayList<>();

        BuildClientHelloAction action = new BuildClientHelloAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setVersion(versions.getValue());
        action.setCipherSuitesLen(ciphers_len.getValue());
        action.setCipherSuites(ciphers.getValue());
        action.setRandom((List<byte[]>) random.getValue());
        action.setSessionId((List<byte[]>) sessionId.getValue());
        if (legacySessionIdLength) {
            action.setSessionIdLen(sessionIdLength.getValue());
        } else {
            action.setSessionIdLength(sessionIdLength.getValue());
        }
        action.setCompressionsLen(compression_len.getValue());
        List<?> compressionValues = methods.getValue();
        if (compressionValues.size() == 1 && compressionValues.get(0) instanceof byte[] raw) {
            // INVALID_COMPRESSION has no TLS-Attacker enum value, so the
            // scenario constant is kept as raw CompressionMethods bytes.
            action.setCompressionBytes(raw);
        } else {
            action.setCompressions((List<CompressionMethod>) compressionValues);
        }
        trace.addTlsAction(action);

        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildServerHello(String alias, Variable handshake_type, Variable version, Variable suite, Variable random, Variable session_len, Variable sessionId, Variable compression){
        List<ProtocolMessage> container = new ArrayList<>();

        List<?> handshakeTypeValues = handshake_type.getValue();
        if (!handshakeTypeValues.isEmpty()
                && handshakeTypeValues.get(0) == HandshakeMessageType.CLIENT_HELLO) {
            BuildWrongSideClientHelloAction action = new BuildWrongSideClientHelloAction(alias, container);
            action.setHandshakeType((List<HandshakeMessageType>) handshakeTypeValues);
            action.setVersion((List<ProtocolVersion>) version.getValue());
            action.setCipherSuite((List<CipherSuite>) suite.getValue());
            action.setRandom((List<byte[]>) random.getValue());
            action.setCompression((List<CompressionMethod>) compression.getValue());
            trace.addTlsAction(action);
            return new ProtocolMessageVariable(container);
        }

        BuildServerHelloAction action = new BuildServerHelloAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setVersion(version.getValue());
        action.setCipherSuite(suite.getValue());
        action.setRandom((List<byte[]>) random.getValue());
        action.setSessionId((List<byte[]>) sessionId.getValue());
        action.setSessionIdLen(session_len.getValue());
        action.setCompression(compression.getValue());
        trace.addTlsAction(action);

        return new ProtocolMessageVariable(container);
    }

    @Override
    @Deprecated
    public Variable buildECDHEServerKeyExchange(String alias, Variable handshake_type, Variable curve_type, Variable named_curve, Variable ec_private, Variable signature_key) {
        return buildECDHEServerKeyExchange(
                alias, handshake_type, curve_type, named_curve, ec_private, signature_key,
                constant(SignatureAlgorithm.ECDSA_SHA256));
    }

    @Override
    public Variable buildECDHEServerKeyExchange(
            String alias, Variable handshake_type, Variable curve_type, Variable named_curve,
            Variable ec_private, Variable signature_key, Variable signature_algorithm) {
        List<ProtocolMessage> container = new ArrayList<>();

        BuildECDHEServerKeyExchangeAction action = new BuildECDHEServerKeyExchangeAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setCurveType(curve_type.getValue());
        action.setNamedCurve(named_curve.getValue());
        action.setECPrivateKey((List<byte[]>) ec_private.getValue());
        action.setSignatureKey((List<byte[]>) signature_key.getValue());
        action.setSignatureAlgorithm(signature_algorithm.getValue());
        trace.addTlsAction(action);

        return new ProtocolMessageVariable(container);
    }

    @Override
    @Deprecated
    public Variable buildECDHEServerKeyExchangeWithSignature(
            String alias, Variable handshake_type, Variable curve_type, Variable named_curve,
            Variable ec_private, Variable signature_key, Variable signature_algorithm) {
        return buildECDHEServerKeyExchange(
                alias, handshake_type, curve_type, named_curve, ec_private, signature_key,
                signature_algorithm);
    }

    @Override
    public Variable buildServerHelloDone(String alias, Variable handshake_type) {
        List<ProtocolMessage> container = new ArrayList<>();

        BuildServerHelloDoneAction action = new BuildServerHelloDoneAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        trace.addTlsAction(action);

        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildECDHClientKeyExchange(String alias, Variable handshake_type, Variable ec_private) {
        List<ProtocolMessage> container = new ArrayList<>();

        BuildECDHClientKeyExchangeAction action = new BuildECDHClientKeyExchangeAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setECPrivateKey((List<byte[]>) ec_private.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildCertificate(String alias, Variable handshakeType, Variable certificate_len, Variable certificate, Variable certificate_request_context_len, Variable certificate_request_context) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildCertificateAction action = new BuildCertificateAction(alias, container);
        action.setHandshakeType(handshakeType.getValue());
        action.setCertificate(certificate.getValue());
        action.setCertificateLen(certificate_len.getValue());
        action.setCertificateRequestContext((List<byte[]>)certificate_request_context.getValue());
        action.setCertificateRequestContextLen(certificate_request_context_len.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildCertificate(String alias, Variable handshakeType, Variable certificate_len, Variable certificate) {
        List<ProtocolMessage> container = new ArrayList<>();
        List<?> handshakeTypeValues = handshakeType.getValue();
        List<HandshakeMessageType> handshakeTypes =
                handshakeTypeValues.size() == 1 && handshakeTypeValues.get(0) instanceof byte[]
                        ? null
                        : (List<HandshakeMessageType>) handshakeTypeValues;
        if (reifyServerCertificateClientHello
                && handshakeTypes != null && !handshakeTypes.isEmpty()
                && handshakeTypes.get(0) == HandshakeMessageType.CLIENT_HELLO) {
            LOGGER.info(
                    "Concretizing TLS 1.2 server Certificate mutation as a wrong-side ClientHello");
            BuildWrongSideClientHelloAction action =
                    new BuildWrongSideClientHelloAction(alias, container);
            action.setHandshakeType(handshakeTypes);
            trace.addTlsAction(action);
            return new ProtocolMessageVariable(container);
        }

        BuildCertificateAction action = new BuildCertificateAction(alias, container);
        action.setHandshakeType(handshakeType.getValue());
        action.setCertificate(certificate.getValue());
        action.setCertificateLen(certificate_len.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    /** Adds a symbolic OCSP response to a zero-based TLS 1.3 Certificate entry. */
    @Override
    public void addCertificateEntryStatusRequestExtension(
            String alias, Variable certificateMessage, int certificateEntryIndex,
            Variable ocspResponse) {
        if (certificateMessage == null) {
            throw new IllegalArgumentException("Certificate message is required");
        }
        List<?> responseValues = ocspResponse == null ? null : ocspResponse.getValue();
        if (responseValues == null || responseValues.size() != 1) {
            throw new IllegalArgumentException("Expected one OCSP response constant or byteRef");
        }
        Object responseValue = responseValues.get(0);
        byte[] ocspResponseBytes;
        if (responseValue instanceof byte[] raw) {
            ocspResponseBytes = raw.clone();
        } else if (responseValue instanceof OcspResponseSpec spec) {
            ocspResponseBytes = OcspResponseFixtureResolver.load(ocspResponseFixtureDirectory, spec);
        } else {
            throw new IllegalArgumentException("Expected one OCSP response constant or byteRef");
        }
        AddCertificateEntryStatusRequestExtensionAction action =
                new AddCertificateEntryStatusRequestExtensionAction(
                        alias, (List<ProtocolMessage>) certificateMessage.getValue());
        action.setCertificateEntryIndex(certificateEntryIndex);
        action.setOcspResponse(ocspResponseBytes);
        trace.addTlsAction(action);
    }

    @Override
    public Variable buildEncryptedExtension(String alias) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildEncryptedExtensionAction action = new BuildEncryptedExtensionAction(alias, container);

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildClientKeyExchange(String alias, Variable handshake_type,
                                           Variable public_key, Variable pre_master_secret) {
        return buildClientKeyExchangeInternal(alias, handshake_type, public_key,
                pre_master_secret, null, null, null);
    }

    @Override
    public Variable buildClientKeyExchange(String alias, Variable handshake_type,
                                           Variable public_key, Variable pre_master_secret,
                                           Variable encrypted_pre_master_secret) {
        if (encrypted_pre_master_secret == null) {
            throw new IllegalArgumentException("Encrypted premaster secret override is missing");
        }
        return buildClientKeyExchangeInternal(alias, handshake_type, public_key,
                pre_master_secret, encrypted_pre_master_secret, null, null);
    }

    @Override
    public Variable buildClientKeyExchange(String alias, Variable handshake_type,
                                           Variable public_key, Variable pre_master_secret,
                                           Variable psk_key_or_field,
                                           Variable psk_identity_or_value) {
        if (psk_key_or_field == null || psk_identity_or_value == null) {
            throw new IllegalArgumentException("ClientKeyExchange byte inputs are missing");
        }
        List<?> firstValues = psk_key_or_field.getValue();
        if (firstValues != null && firstValues.size() == 1
                && firstValues.get(0) instanceof ClientKeyExchangeField field) {
            return switch (field) {
                case ENCRYPTED_PREMASTER_SECRET -> buildClientKeyExchangeInternal(alias,
                        handshake_type, public_key, pre_master_secret,
                        psk_identity_or_value, null, null);
                case PSK_IDENTITY -> buildClientKeyExchangeInternal(alias,
                        handshake_type, public_key, pre_master_secret,
                        null, null, psk_identity_or_value);
            };
        }
        return buildClientKeyExchangeInternal(alias, handshake_type, public_key,
                pre_master_secret, null, psk_key_or_field, psk_identity_or_value);
    }

    private Variable buildClientKeyExchangeInternal(String alias, Variable handshake_type,
                                                     Variable public_key, Variable pre_master_secret,
                                                     Variable encrypted_pre_master_secret,
                                                     Variable psk_key, Variable psk_identity) {
        List<ProtocolMessage> container = new ArrayList<>();

        BuildRSAClientKeyExchangeAction action =
                new BuildRSAClientKeyExchangeAction(alias, container);
        action.setHandshakeTypeContainer(handshake_type.getValue());
        action.setPublicKeyContainer((List<PublicKeyContent>) public_key.getValue());
        action.setPreMasterSecretContainer((List<byte[]>) pre_master_secret.getValue());
        if (encrypted_pre_master_secret != null) {
            action.setEncryptedPreMasterSecret(encrypted_pre_master_secret.getValue());
        }
        if (psk_key != null) {
            action.setPskKey(psk_key.getValue());
        }
        if (psk_identity != null) {
            action.setPskIdentity(psk_identity.getValue());
        }
        trace.addTlsAction(action);

        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildEncryptedExtension(String alias, Variable handshake_type) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildEncryptedExtensionAction action = new BuildEncryptedExtensionAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildCertificateRequest(String alias, Variable handshake_type, Variable certificate_type, Variable certificate_type_length, Variable certificate_algo, Variable certificate_algo_length){
        List<ProtocolMessage> container = new ArrayList<>();
        BuildCertificateRequestAction action = new BuildCertificateRequestAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setClientCertificateTypes(certificate_type.getValue());
        action.setClientCertificateTypesLen(certificate_type_length.getValue());
        action.setSignatureAndHashAlgorithms(certificate_algo.getValue());
        action.setSignatureAndHashAlgorithmsLen(certificate_algo_length.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildCertificateRequest(String alias, Variable handshake_type, Variable certificate_context_len, Variable certificate_context) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildCertificateRequestAction action = new BuildCertificateRequestAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setCertificateRequestContext((List<byte[]>) certificate_context.getValue());
        action.setCertificateRequestContextLen(certificate_context_len.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildCertificateVerify(String alias, Variable handshake_type, Variable certificate_private_key) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildCertificateVerifyAction action = new BuildCertificateVerifyAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setCertificatePrivateKey((List<byte[]>) certificate_private_key.getValue());
        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildCertificateVerify(String alias, Variable handshake_type, Variable signatureHashAlgorithm, Variable certificate_private_key) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildCertificateVerifyAction action = new BuildCertificateVerifyAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setSignature_and_hash_algorithm_container(signatureHashAlgorithm.getValue());
        action.setCertificatePrivateKey((List<byte[]>) certificate_private_key.getValue());
        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildCertificateVerify(String alias, Variable handshake_type, Variable wireSignatureHashAlgorithm, Variable signingSignatureHashAlgorithm, Variable certificate_private_key) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildCertificateVerifyAction action = new BuildCertificateVerifyAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setSignature_and_hash_algorithm_container(wireSignatureHashAlgorithm.getValue());
        action.setSigningSignatureAndHashAlgorithmContainer(
                (List<SignatureAndHashAlgorithm>) signingSignatureHashAlgorithm.getValue());
        action.setCertificatePrivateKey((List<byte[]>) certificate_private_key.getValue());
        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildChangeCipherSpec(String alias) {
        return buildChangeCipherSpec(alias, true);
    }

    @Override
    public Variable buildChangeCipherSpec(String alias, boolean ccsProtocolTypeValid) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildChangeCipherSpecAction action = new BuildChangeCipherSpecAction(alias, container);
        action.setCcsProtocolTypeValid(ccsProtocolTypeValid);

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildChangeCipherSpec(String alias, Variable ccsProtocolTypeValid) {
        List<?> values = ccsProtocolTypeValid == null ? null : ccsProtocolTypeValid.getValue();
        if (values == null || values.size() != 1 || !(values.get(0) instanceof Boolean value)) {
            throw new IllegalArgumentException("CCS payload validity must be one boolean value");
        }
        return buildChangeCipherSpec(alias, value);
    }

    @Override
    public Variable buildHeartbeat(String alias, Variable heartbeatType, Variable declaredPayloadLength) {
        return buildHeartbeat(alias, heartbeatType, declaredPayloadLength,
                new ConstantVariable<>(List.of(new byte[] {0x41})),
                new ConstantVariable<>(List.of(new byte[16])));
    }

    @Override
    public Variable buildHeartbeat(String alias, Variable heartbeatType, Variable declaredPayloadLength,
                                   Variable payload, Variable padding) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildHeartbeatAction action = new BuildHeartbeatAction(alias, container);
        action.setHeartbeatMessageType(heartbeatType.getValue());
        action.setDeclaredPayloadLength(declaredPayloadLength.getValue());
        action.setPayload((List<byte[]>) payload.getValue());
        action.setPadding((List<byte[]>) padding.getValue());
        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildApplicationData(String alias, Variable payload) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildApplicationDataAction action = new BuildApplicationDataAction(alias, container);
        action.setPayload((List<byte[]>) payload.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildEarlyData(String alias, Variable payload) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildEarlyDataAction action = new BuildEarlyDataAction(alias, container);
        action.setPayload((List<byte[]>) payload.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildFinished(String alias, Variable handshake_type) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildFinishedAction action = new BuildFinishedAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildFinished(String alias, Variable handshake_type, Variable verify_data) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildFinishedAction action = new BuildFinishedAction(alias, container);
        action.setHandshakeType(handshake_type.getValue());
        action.setVerifyData((List<byte[]>) verify_data.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildAlert(String alias, Variable level, Variable description) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildAlertAction action = new BuildAlertAction(alias, container);
        action.setAlertLevel(level.getValue());
        action.setAlertDescription(description.getValue());

        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable buildNewSessionTicket(String alias, Variable ticket) {
        List<ProtocolMessage> container = new ArrayList<>();

        BuildNewSessionTicket action = new BuildNewSessionTicket(alias, container);
        action.setTicket((List<SessionTicket>) ticket.getValue());
        trace.addTlsAction(action);

        return new ProtocolMessageVariable(container);
    }

    @Override
    public void addSupportedVersionExtension(String alias, Variable extension_len, Variable handshake_message, Variable supported_versions){
        AddSupportedVersionAction action = new AddSupportedVersionAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(supported_versions.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addSignatureAlgorithmExtension(String alias, Variable extension_len, Variable handshake_message, Variable algorithms){
        AddSignatureAndHashAlgorithmAction action = new AddSignatureAndHashAlgorithmAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(algorithms.getValue());
        action.setExtensionLen(extension_len.getValue());

        trace.addTlsAction(action);
    }

    @Override
    public void addSignatureAlgorithmCertExtension(String alias, Variable extension_len, Variable handshake_message, Variable algorithms){
        AddSignatureAlgorithmCertsAction action = new AddSignatureAlgorithmCertsAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(algorithms.getValue());
        action.setExtensionLen(extension_len.getValue());

        trace.addTlsAction(action);
    }

    @Override
    public void addSupportedSignatureAlgorithmExtension(String alias, Variable handshake_message, Variable supported_signature_algorithms) {
        AddSignatureAndHashAlgorithmAction action = new AddSignatureAndHashAlgorithmAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(supported_signature_algorithms.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addNamedCurvesExtension(String alias, Variable handshake_message, Variable named_curves) {
        AddSupportedGroupAction action = new AddSupportedGroupAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(named_curves.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addSupportedGroupExtension(String alias, Variable extension_len, Variable handshake_message, Variable supported_groups){
        AddSupportedGroupAction action = new AddSupportedGroupAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(supported_groups.getValue());
        action.setExtensionLen(extension_len.getValue());

        trace.addTlsAction(action);
    }

    @Override
    public void addECPointFormatsExtension(String alias, Variable extension_len,
                                           Variable handshake_message, Variable point_formats) {
        AddRawExtensionAction action = new AddRawExtensionAction(
                alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionTypeValues(List.of(new byte[] {0x00, 0x0b}));
        List<?> formats = point_formats.getValue();
        if (formats != null && !formats.isEmpty()
                && formats.get(0) instanceof de.rub.nds.tlsattacker.core.constants.ECPointFormat) {
            if (formats.size() > 0xFF) {
                throw new IllegalArgumentException("EC point-format vector must fit in one byte");
            }
            byte[] encoded = new byte[formats.size() + 1];
            encoded[0] = (byte) formats.size();
            for (int index = 0; index < formats.size(); index++) {
                Object format = formats.get(index);
                if (!(format instanceof de.rub.nds.tlsattacker.core.constants.ECPointFormat)) {
                    throw new IllegalArgumentException("EC point-format list must contain only typed formats");
                }
                encoded[index + 1] = ((de.rub.nds.tlsattacker.core.constants.ECPointFormat) format).getValue();
            }
            action.setExtensionDataValues(List.of(encoded));
        } else {
            action.setExtensionDataValues(formats);
        }
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addServerNameIndicationExtension(String alias, Variable extension_len,
            Variable handshake_message, String hostname) {
        if (hostname == null || hostname.isBlank() || !hostname.chars().allMatch(c -> c > 0x20 && c < 0x7f)) {
            throw new IllegalArgumentException("SNI hostname must be non-empty printable ASCII");
        }
        byte[] hostnameBytes = hostname.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        int serverNameListLength = hostnameBytes.length + 3;
        if (hostnameBytes.length > 0xffff || serverNameListLength > 0xffff) {
            throw new IllegalArgumentException("SNI hostname exceeds the TLS extension length limit");
        }
        byte[] extensionData = new byte[2 + serverNameListLength];
        extensionData[0] = (byte) (serverNameListLength >>> 8);
        extensionData[1] = (byte) serverNameListLength;
        extensionData[2] = 0; // host_name
        extensionData[3] = (byte) (hostnameBytes.length >>> 8);
        extensionData[4] = (byte) hostnameBytes.length;
        System.arraycopy(hostnameBytes, 0, extensionData, 5, hostnameBytes.length);

        AddRawExtensionAction action = new AddRawExtensionAction(alias,
                (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        action.setExtensionTypeValues(List.of(new byte[] {0x00, 0x00}));
        action.setExtensionDataValues(List.of(extensionData));
        trace.addTlsAction(action);
    }

    @Override
    public void addPSKExchangeModeExtension(String alias, Variable extension_len, Variable handshake_message, Variable psk_exchange_modes) {
        AddPSKExchangeModeAction action = new AddPSKExchangeModeAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(psk_exchange_modes.getValue());
        action.setExtensionLen(extension_len.getValue());

        trace.addTlsAction(action);
    }

    @Override
    public void addCHPreSharedKeyExtension(String alias, Variable extension_len, Variable handshake_message, Variable ticket) {
        AddCHPreSharedKeyAction action = new AddCHPreSharedKeyAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions((List<SessionTicket>) ticket.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addOidFiltersExtension(String alias, Variable extension_len, Variable handshake_message,
                                       Variable filters) {
        if (filters == null) {
            throw new IllegalArgumentException("OID filters must not be null");
        }
        List<String> oids = new ArrayList<>();
        List<byte[]> valuesDer = new ArrayList<>();
        var seenOids = EnumSet.noneOf(CertificateExtensionOid.class);
        for (Object item : filters.getValue()) {
            if (!(item instanceof OidFilterSpec filter)) {
                throw new IllegalArgumentException("Expected an OID filter term: " + item);
            }
            if (!seenOids.add(filter.oid())) {
                throw new IllegalArgumentException("Duplicate OID filter: " + filter.oid());
            }
            oids.add(filter.oid().dottedDecimal());
            valuesDer.add(OidFilterEncoder.encodeValue(filter));
        }

        AddOidFiltersAction action = new AddOidFiltersAction(
                alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(oids);
        action.setValuesDer(valuesDer);
        if (extension_len != null) {
            action.setExtensionLen(extension_len.getValue());
        }
        trace.addTlsAction(action);
    }

    @Override
    public void setCHPreSharedKeyBinder(String alias, Variable handshake_message, Variable binder) {
        SetCHPreSharedKeyBinderAction action =
                new SetCHPreSharedKeyBinderAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setBinderValues((List<byte[]>) binder.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addSHPreSharedKeyExtension(String alias, Variable extension_len, Variable handshake_message, Variable selected_identity) {
        AddSHPreSharedKeyAction action = new AddSHPreSharedKeyAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(selected_identity.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public Variable buildEmptyKeyShareEntryList() {
        List<KeyShareEntry> container = new ArrayList<>();
        return new ConstantVariable<KeyShareEntry>(container);
    }

    @Override
    public void addKeyShareEntry(String alias, Variable entry_list, Variable nonce, Variable named_group) {
        List<KeyShareEntry> keyShareEntryList = (List<KeyShareEntry>) entry_list.getValue();
        BuildKeyShareEntryAction keyShareEntryAction = new BuildKeyShareEntryAction(alias, keyShareEntryList);
        keyShareEntryAction.setNamedGroup(named_group.getValue());
        keyShareEntryAction.setPrivateKey((List<byte[]>) nonce.getValue());
        trace.addTlsAction(keyShareEntryAction);
    }

    @Override
    public void addKeyShareEntry(String alias, Variable entry_list, Variable nonce,
                                 Variable named_group, Variable public_key) {
        List<KeyShareEntry> keyShareEntryList = (List<KeyShareEntry>) entry_list.getValue();
        BuildKeyShareEntryAction keyShareEntryAction = new BuildKeyShareEntryAction(alias, keyShareEntryList);
        keyShareEntryAction.setNamedGroup(named_group.getValue());
        keyShareEntryAction.setPrivateKey((List<byte[]>) nonce.getValue());
        keyShareEntryAction.setPublicKey((List<byte[]>) public_key.getValue());
        trace.addTlsAction(keyShareEntryAction);
    }

    @Override
    public void addEarlyDataExtension(String alias, Variable extension_len, Variable handshake_message) {
        AddEarlyDataAction action = new AddEarlyDataAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addPostHandshakeExtension(String alias, Variable extension_len, Variable handshake_message) {
        AddPostHandshakeAuthAction action = new AddPostHandshakeAuthAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addKeyShareExtension(String alias, Variable extension_len, Variable handshake_message, Variable key_share_entry_list) {
        AddKeyShareAction action = new AddKeyShareAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(key_share_entry_list.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addHRRKeyShareExtension(String alias, Variable extension_len, Variable handshake_message, Variable named_group) {
        AddHRRKeyShareAction action = new AddHRRKeyShareAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensions(named_group.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addPostHandshakeAuthExtension(String alias, Variable extension_len, Variable handshake_message) {
        AddPostHandshakeAuthAction action = new AddPostHandshakeAuthAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addRenegotiationInfoExtension(String alias, Variable extension_len, Variable handshake_message) {
        AddRenegotiationInfoAction action = new AddRenegotiationInfoAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addCKSExtension(String alias, Variable extension_len, Variable handshake_message) {
        AddCKSAction action = new AddCKSAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addClientCertificateTypeExtension(String alias, Variable extension_len,
            Variable handshake_message, Variable certificate_type) {
        addFixedTypeExtension(alias, extension_len, handshake_message,
                ExtensionType.CLIENT_CERTIFICATE_TYPE, certificate_type.getValue());
    }

    @Override
    public void addServerCertificateTypeExtension(String alias, Variable extension_len,
            Variable handshake_message, Variable certificate_type) {
        addFixedTypeExtension(alias, extension_len, handshake_message,
                ExtensionType.SERVER_CERTIFICATE_TYPE, certificate_type.getValue());
    }

    @Override
    public void addSessionTicketExtension(String alias, Variable extension_len,
            Variable handshake_message) {
        addFixedTypeExtension(alias, extension_len, handshake_message,
                ExtensionType.SESSION_TICKET, List.of());
    }

    @Override
    public void addECHExtension(String alias, Variable extension_len,
            Variable handshake_message, Variable extension_data) {
        addFixedTypeExtension(alias, extension_len, handshake_message,
                ExtensionType.ENCRYPTED_CLIENT_HELLO, extension_data.getValue());
    }

    @Override
    public void buildRetryConfigExtension(String alias, Variable extension_len,
            Variable handshake_message, Variable retry_configs) {
        addECHExtension(alias, extension_len, handshake_message, retry_configs);
    }

    private void addFixedTypeExtension(String alias, Variable extension_len,
            Variable handshake_message, ExtensionType extensionType, List<?> extensionData) {
        AddRawExtensionAction action = new AddRawExtensionAction(alias,
                (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        action.setExtensionTypeValues(List.of(extensionType.getValue()));
        action.setExtensionDataValues(extensionData);
        trace.addTlsAction(action);
    }

    @Override
    public void addExtensionLen(String alias, Variable extension_len, Variable handshake_message) {
        AddExtensionLenAction action = new AddExtensionLenAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setExtensionLen(extension_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addHandshakeLen(String alias, Variable handshake_len, Variable handshake_message) {
        AddHandshakeLenAction action = new AddHandshakeLenAction(alias, (List<ProtocolMessage>) handshake_message.getValue());
        action.setHandshakeLen(handshake_len.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public Variable buildInvalidPaddingRSAClientKeyExchange(Variable publicKey, Variable serverRandom, Variable clientRandom, Variable nonce, String alias) {
        List<ProtocolMessage> container = new ArrayList<>();
        BuildInvalidPaddingRSAClientKeyExchangeAction action = new BuildInvalidPaddingRSAClientKeyExchangeAction(alias, container);
        action.setPublicKeyContainer((List<PublicKeyContent>) publicKey.getValue());
        action.setServerRandom((List<byte[]>) serverRandom.getValue());
        action.setClientRandom((List<byte[]>) clientRandom.getValue());
        action.setNonce((List<byte[]>) nonce.getValue());


        trace.addTlsAction(action);
        return new ProtocolMessageVariable(container);
    }

    @Override
    public Variable calculateMessageDigest(Variable... messages) {
        List<MessageDigestCollector> container = new ArrayList<>();
        CalculateMessageDigestAction action = new CalculateMessageDigestAction(container);
        for(Variable message : messages) {
            action.appendMessage(((MessageVariable)message).getProtocolMessages());
        }

        trace.addTlsAction(action);
        return new ConstantVariable<MessageDigestCollector>(container);
    }

    @Override
    public Variable changeCertificate(Variable variable, Variable after_certificate, String alias) {
        MessageVariable messageVariable = (MessageVariable) variable;
        CertificateVariable after_variable = (CertificateVariable) after_certificate;
        ChangeCertificateAction action = new ChangeCertificateAction(alias, messageVariable.getProtocolMessages(), messageVariable.getRecordMessages());
        action.setAfter_entries(after_variable.getValue());

        trace.addTlsAction(action);

        return variable;
    }

    @Override
    public Variable changeVerifyData(Variable message, Variable masterSecret, String alias){
        MessageVariable messageVariable = (MessageVariable) message;
        ChangeVerifyDataAction action = new ChangeVerifyDataAction(alias, messageVariable.getProtocolMessages(), messageVariable.getRecordMessages());
        action.setMasterSecret_container((List<byte[]>) masterSecret.getValue());

        trace.addTlsAction(action);

        return message;
    }

    @Override
    public Variable calculateMasterSecret(String clientAlias, String serverAlias, Variable preMasterSecret, Variable clientRandom, Variable serverRandom){
        List<byte[]> masterSecret = new ArrayList<>();

        CalculateMasterSecret action = new CalculateMasterSecret(clientAlias, serverAlias, masterSecret);
        action.setPreMasterSecret_container((List<byte[]>) preMasterSecret.getValue());
        action.setClientRandom_container((List<byte[]>) clientRandom.getValue());
        action.setServerRandom_container((List<byte[]>) serverRandom.getValue());

        trace.addTlsAction(action);

        return new ConstantVariable<byte[]>(masterSecret);
    }

    @Override
    public Variable reEncryptRSAClientKeyExchange(Variable msg, Variable premasterSecret, Variable encryptKey, String alias){
        MessageVariable messageVariable = (MessageVariable) msg;

        ReEncryptRSAClientKeyExchange reEncryptRSAClientKeyExchange = new ReEncryptRSAClientKeyExchange(alias, messageVariable.getProtocolMessages(), messageVariable.getRecordMessages());
        reEncryptRSAClientKeyExchange.setEncryptKey_container(
                (List<PublicKeyContent>) encryptKey.getValue());
        reEncryptRSAClientKeyExchange.setPreMasterSecret_container((List<byte[]>) premasterSecret.getValue());
        trace.addTlsAction(reEncryptRSAClientKeyExchange);

        return msg;
    }

    @Override
    public Variable generateVerifyData(String alias) {
        List<byte[]> verifyData = new ArrayList<>();
        GenerateVerifyDataAction action = new GenerateVerifyDataAction(alias, verifyData);
        trace.addTlsAction(action);

        return new ConstantVariable(verifyData);
    }

    @Override
    public void updateContext(String alias, Variable msg, boolean isSent){
        MessageVariable messageVariable = (MessageVariable) msg;
        UpdateContextAction action = new UpdateContextAction(alias, ((List<ProtocolMessage>) messageVariable.getProtocolMessages()), isSent);
        trace.addTlsAction(action);
    }

    @Override
    public void setUpPSK(String alias, Variable psk) {
        SetUpPSKAction action = new SetUpPSKAction(alias);
        action.setPSK((List<PskSet>) psk.getValue());
        trace.addTlsAction(action);
    }

    @Override
    public void addPaddingExtension(String alias, Variable padding_length, Variable padding_pattern,
                                    Variable handshake_message) {
        List<Integer> lengths = integerField(padding_length, 2, "padding.length");
        if (lengths.size() != 1) {
            throw new IllegalArgumentException("Padding extension requires exactly one length value");
        }
        int length = lengths.get(0);
        List<?> patterns = padding_pattern == null ? null : padding_pattern.getValue();
        if (patterns == null || patterns.size() != 1) {
            throw new IllegalArgumentException("Padding extension requires exactly one padding pattern");
        }
        Object patternValue = patterns.get(0);
        AddPaddingExtensionAction action = new AddPaddingExtensionAction(
                alias, (List<ProtocolMessage>) handshake_message.getValue());
        if (patternValue instanceof byte[] rawPadding) {
            action.setPaddingBytes(rawPadding.clone());
            action.setExtensionLenExact(length);
        } else if (patternValue instanceof mta.maude.constant.PaddingPattern symbolicPattern) {
            action.setPaddingBytes(symbolicPattern.toBytes(length));
            if (padding_length.getValue().get(0) instanceof byte[]) {
                action.setExtensionLenExact(length);
            }
        } else {
            throw new IllegalArgumentException("Unsupported padding pattern: " + patternValue);
        }
        trace.addTlsAction(action);
    }

    @Override
    public void addHeartbeatExtension(String alias, Variable heartbeatMode,
                                      Variable handshakeMessage) {
        AddHeartbeatExtensionAction action = new AddHeartbeatExtensionAction(
                alias, (List<ProtocolMessage>) handshakeMessage.getValue());
        action.setHeartbeatMode(heartbeatMode.getValue());
        trace.addTlsAction(action);
    }

}
