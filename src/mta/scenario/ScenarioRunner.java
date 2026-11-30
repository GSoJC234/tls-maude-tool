package mta.scenario;

import com.fasterxml.jackson.databind.ObjectMapper;
import mta.config.Config;
import mta.config.Node;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileLoader;
import mta.user.profile.TLSProfiles;
import mta.user.profile.TLSRole;
import mta.user.profile.TestRole;
import mta.user.common.ByteReferenceRegistry;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.tree.ParseTree;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import mta.scenario.antlr.ScenarioLexer;
import mta.scenario.antlr.ScenarioParser;
import mta.scenario.antlr.ScenarioTransformVisitor;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ScenarioRunner {

    private Path testerConfigPath;
    private Path outputDir;
    private Path tlsAttackerConfigPath;
    private String scenario;
    private List<Node> nodes;
    private TargetExecutionMetadata targetExecutionMetadata = TargetExecutionMetadata.empty();
    private MitmRuntimeConfig mitmRuntimeConfig;
    private ByteReferenceRegistry byteReferences;
    private String httpProbeAlias;

    public ScenarioRunner(String sceanrio, Path testerConfigPath, Path outputDir) {
        this.scenario = sceanrio;
        this.testerConfigPath = testerConfigPath;
        URL url = ScenarioRunner.class.getResource("/tls-attacker/default_config.xml");
        if (url == null) throw new RuntimeException("default_config.xml not found!");
        try {
            this.tlsAttackerConfigPath = Path.of(url.toURI());
        } catch (URISyntaxException e) {
            throw new RuntimeException(e);
        }
        this.outputDir = outputDir;
    }
    public ScenarioRunner(Path sceanrioPath, Path testerConfigPath, Path tlsAttackerConfigPath, Path outputDir) {
        this.scenario = readFile(sceanrioPath);
        this.testerConfigPath = testerConfigPath;
        this.tlsAttackerConfigPath = tlsAttackerConfigPath;
        this.outputDir = outputDir;
    }

    public ScenarioRunner(
            Path scenarioPath,
            String mode,
            String ip,
            int port,
            String caCertificatePath,
            String certificatePath,
            String privateKeyPath,
            Path tlsAttackerConfigPath,
            Path outputDir) {
        this(scenarioPath, mode, ip, port, caCertificatePath, certificatePath, privateKeyPath,
                tlsAttackerConfigPath, outputDir, null);
    }

    public ScenarioRunner(
            Path scenarioPath,
            String mode,
            String ip,
            int port,
            String caCertificatePath,
            String certificatePath,
            String privateKeyPath,
            Path tlsAttackerConfigPath,
            Path outputDir,
            Path targetProfilePath) {
        this(scenarioPath, mode, ip, port, caCertificatePath, certificatePath, privateKeyPath,
                tlsAttackerConfigPath, outputDir, targetProfilePath, null, null, null);
    }

    public ScenarioRunner(
            Path scenarioPath,
            String mode,
            String ip,
            int port,
            String caCertificatePath,
            String certificatePath,
            String privateKeyPath,
            Path tlsAttackerConfigPath,
            Path outputDir,
            Path targetProfilePath,
            Path byteProfilePath,
            Path byteDeviationPath,
            Path byteValueDomainPath) {
        this.scenario = readFile(scenarioPath);
        // Rebuild current DSL bindings and check referenced IDs and kinds before opening a connection.
        this.byteReferences = ByteReferenceRegistry.forScenario(this.scenario, byteProfilePath,
                byteDeviationPath, byteValueDomainPath);
        this.tlsAttackerConfigPath = tlsAttackerConfigPath;
        this.outputDir = outputDir;
        if (targetProfilePath != null) {
            TLSProfiles profiles = new TLSProfileLoader().loadTLSProfiles(targetProfilePath);
            TLSProfile testerProfile = profiles.getTester();
            Map.Entry<String, TLSProfile> mitmEntry = profiles.getProfiles().entrySet().stream()
                    .filter(entry -> entry.getValue().getTestRole() == TestRole.MITM)
                    .findFirst().orElse(null);
            if (mitmEntry != null) {
                if (profiles.getProfiles().size() != 3
                        || profiles.getProfiles().values().stream()
                                .filter(profile -> profile.getTestRole() == TestRole.Target).count() != 2
                        || profiles.getProfiles().values().stream()
                                .filter(profile -> profile.getTestRole() == TestRole.Target
                                        && profile.getTlsRole() == TLSRole.Server).count() != 1
                        || profiles.getProfiles().values().stream()
                                .filter(profile -> profile.getTestRole() == TestRole.Target
                                        && profile.getTlsRole() == TLSRole.Client).count() != 1) {
                    throw new IllegalArgumentException(
                            "MITM profile requires one Server Target, one Client Target, and one MITM node");
                }
                TLSProfile mitm = mitmEntry.getValue();
                String mitmCertificate = resolveProfilePath(targetProfilePath, mitm.getCertificatePath());
                String mitmPrivateKey = resolveProfilePath(targetProfilePath, mitm.getPrivateKeyPath());
                mitmRuntimeConfig = new MitmRuntimeConfig(
                        mitm.getIp(), requiredPort(mitm.getPort(), "MITM Port"),
                        mitm.getConnectionIp(),
                        requiredPort(mitm.getConnectionPort(), "MITM ConnectionPort"),
                        mitmCertificate, mitmPrivateKey);
                Node node = new Node();
                node.setId(mitmEntry.getKey());
                node.setMode("mitm");
                node.setIp(mitmRuntimeConfig.listenIp());
                node.setPort(mitmRuntimeConfig.listenPort());
                node.setConnectionIp(mitmRuntimeConfig.serverIp());
                node.setConnectionPort(mitmRuntimeConfig.serverPort());
                node.setCaCertificatePath(mitm.getCaCertificatePath());
                node.setCertificatePath(mitmCertificate);
                node.setPrivateKeyPath(mitmPrivateKey);
                this.nodes = List.of(node);
            } else {
                Node testerNode = buildNode(mode, ip, port,
                        caCertificatePath, certificatePath, privateKeyPath);
                if (testerProfile != null) {
                    applyTesterProfilePaths(testerNode, testerProfile, targetProfilePath);
                }
                this.nodes = List.of(testerNode);
                this.targetExecutionMetadata = new TargetExecutionMetadataLoader().load(targetProfilePath);
            }
        } else {
            this.nodes = List.of(buildNode(mode, ip, port,
                    caCertificatePath, certificatePath, privateKeyPath));
        }
    }

    private static int requiredPort(Integer port, String fieldName) {
        if (port == null) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return port;
    }

    private static String resolveProfilePath(Path profilePath, String configuredPath) {
        if (configuredPath == null || configuredPath.isBlank()) {
            throw new IllegalArgumentException("MITM certificate and private key paths are required");
        }
        Path path = Path.of(configuredPath);
        if (!path.isAbsolute()) {
            path = profilePath.toAbsolutePath().normalize().getParent().resolve(path);
        }
        return path.normalize().toString();
    }

    private static void applyTesterProfilePaths(Node node, TLSProfile testerProfile, Path profilePath) {
        // Configured tester credentials are authoritative; CLI values are fallbacks.
        node.setCaCertificatePath(resolveOptionalProfilePath(
                profilePath, testerProfile.getCaCertificatePath(), node.getCaCertificatePath()));
        node.setCertificatePath(resolveOptionalProfilePath(
                profilePath, testerProfile.getCertificatePath(), node.getCertificatePath()));
        node.setPrivateKeyPath(resolveOptionalProfilePath(
                profilePath, testerProfile.getPrivateKeyPath(), node.getPrivateKeyPath()));
        System.out.println("TLS profile tester paths: CA=" + node.getCaCertificatePath()
                + ", certificate=" + node.getCertificatePath()
                + ", private key=" + node.getPrivateKeyPath());
    }

    private static String resolveOptionalProfilePath(
            Path profilePath, String configuredPath, String fallbackPath) {
        if (configuredPath == null || configuredPath.isBlank()) {
            return fallbackPath;
        }
        Path path = Path.of(configuredPath);
        if (!path.isAbsolute()) {
            path = profilePath.toAbsolutePath().normalize().getParent().resolve(path);
        }
        return path.normalize().toString();
    }


    private String readFile(Path scenarioPath) {
        try {
            return Files.readString(scenarioPath);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    public void execute() {
        // Logger Out Path
        LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        System.setProperty("logFilePath", outputDir.toString());
        ctx.reconfigure();

        createExecutor().execute();
    }

    /** Materialize and compile the exact runtime Java test without connecting to the target. */
    public String prepareJavaTestCase() {
        ScenarioExecutor executor = createExecutor();
        executor.compileOnly();
        return executor.javaSource();
    }

    /** Add a fixed HTTP effect probe after the model-generated actions on this connection. */
    public ScenarioRunner withHttpProbe(String connectionAlias) {
        if (connectionAlias == null || connectionAlias.isBlank()) {
            throw new IllegalArgumentException("HTTP probe requires a connection alias");
        }
        this.httpProbeAlias = connectionAlias;
        return this;
    }

    private ScenarioExecutor createExecutor() {
        List<Node> nodeList = nodes != null ? nodes : getConfig().getNodes();
        String transformedScenario = scenarioTransform(scenario, nodeList);
        if (httpProbeAlias != null) {
            if (nodeList.size() != 1 || !"client".equalsIgnoreCase(nodeList.get(0).getMode())) {
                throw new IllegalArgumentException("HTTP probe currently requires a client tester");
            }
            String alias = "\"" + httpProbeAlias + "\"";
            int lastConnect = transformedScenario.lastIndexOf("session.connect(" + alias);
            int lastClose = transformedScenario.lastIndexOf("session.close(" + alias);
            if (lastConnect < 0 || lastClose > lastConnect) {
                throw new IllegalArgumentException(
                        "HTTP probe requires an open client connection in the generated Scen: "
                                + httpProbeAlias);
            }
        }
        return new ScenarioExecutor(
                transformedScenario, tlsAttackerConfigPath.toString(),
                targetExecutionMetadata, mitmRuntimeConfig, byteReferences, httpProbeAlias);
    }

    private Node buildNode(
            String mode,
            String ip,
            int port,
            String caCertificatePath,
            String certificatePath,
            String privateKeyPath) {
        String normalizedMode = mode.trim().toLowerCase(Locale.ROOT);
        if (!normalizedMode.equals("client") && !normalizedMode.equals("server")) {
            throw new IllegalArgumentException("mode must be client or server: " + mode);
        }

        Node node = new Node();
        node.setMode(normalizedMode);
        node.setId(normalizedMode.equals("server") ? "N2 . SI" : "N1 . CI");
        node.setIp(ip);
        node.setPort(port);
        node.setCaCertificatePath(caCertificatePath);
        node.setCertificatePath(certificatePath);
        node.setPrivateKeyPath(privateKeyPath);
        return node;
    }

    private Config getConfig() {
        try {
            ObjectMapper mapper = new ObjectMapper();
            return mapper.readValue(testerConfigPath.toFile(), Config.class);
        } catch (IOException e) {
            throw new RuntimeException("Failed to parse JSON mta.config file: " + testerConfigPath, e);
        }
    }

    private String scenarioTransform(String input, List<Node> nodeList) {
        CharStream charStream = CharStreams.fromString(input);
        ScenarioLexer lexer = new ScenarioLexer(charStream);
        BaseErrorListener failOnSyntaxError = new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol,
                                    int line, int charPositionInLine, String message,
                                    RecognitionException cause) {
                throw new IllegalArgumentException("Invalid tester scenario at " + line + ":"
                        + (charPositionInLine + 1) + ": " + message, cause);
            }
        };
        lexer.removeErrorListeners();
        lexer.addErrorListener(failOnSyntaxError);
        CommonTokenStream tokens = new CommonTokenStream(lexer);
        ScenarioParser parser = new ScenarioParser(tokens);
        parser.removeErrorListeners();
        parser.addErrorListener(failOnSyntaxError);

        ParseTree tree = parser.program();

        ScenarioTransformVisitor visitor = new ScenarioTransformVisitor();
        visitor.setNodes(nodeList);

        return visitor.visit(tree);
    }

}
