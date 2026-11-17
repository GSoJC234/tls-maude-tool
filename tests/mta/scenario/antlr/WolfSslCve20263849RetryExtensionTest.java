package mta.scenario.antlr;

import de.rub.nds.tlsattacker.core.protocol.message.extension.ExtensionMessage;
import de.rub.nds.tlsattacker.core.protocol.message.EncryptedExtensionsMessage;
import de.rub.nds.tlsattacker.core.protocol.serializer.EncryptedExtensionsSerializer;
import de.rub.nds.tlsattacker.core.state.State;
import de.rub.nds.tlsattacker.core.workflow.WorkflowTrace;
import de.rub.nds.tlsattacker.core.workflow.action.custom.extension.AddRawExtensionAction;
import de.rub.nds.tlsattacker.transport.ConnectionEndType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import javax.tools.ToolProvider;
import mta.config.Node;
import mta.maude.constant.MessageSize;
import mta.maude.constant.HandshakeMessageType;
import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.UserScenarioModuleBuilder;
import mta.maude.module.renderer.BehaviorDeviationSpecificationRenderer;
import mta.protocol.Variable;
import mta.scenario.session.TLSSession;
import mta.scenario.variable.ConstantVariable;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** Checks that the ECH retry body produces the original 570-byte extension vector. */
public final class WolfSslCve20263849RetryExtensionTest {
    private WolfSslCve20263849RetryExtensionTest() { }

    public static void main(String[] args) throws Exception {
        Path fixture = Path.of("tests/fixtures/old/cve-2026-3849");
        GeneratedTestModuleSpec spec = new UserScenarioModuleBuilder().fromDirectory(fixture);
        String deviation = new BehaviorDeviationSpecificationRenderer()
                .render(spec.getBehaviorDeviationSpecification());
        check(deviation.contains("setM(#echRetryConfigs, mv[invalidByteRef(0)])"),
                "DSL deviation must select the ECH retry field");
        byte[] body = spec.getByteReferences().resolve("0", true);
        check(body.length == 564, "ECH retry extension body must be 564 bytes");

        TLSSession session = new TLSSession("resources/tls-attacker/default_config.xml");
        Variable message = session.buildEncryptedExtension("N1 . SI",
                session.constant(HandshakeMessageType.ENCRYPTED_EXTENSION));
        session.buildRetryConfigExtension("N1 . SI", session.constant(MessageSize.VALID),
                message, new ConstantVariable<>(List.of(body)));

        Field traceField = TLSSession.class.getDeclaredField("trace");
        traceField.setAccessible(true);
        WorkflowTrace trace = (WorkflowTrace) traceField.get(session);
        Object action = trace.getTlsActions().getLast();
        check(action instanceof AddRawExtensionAction,
                "Retry builder must append one raw ECH extension");
        Method generate = AddRawExtensionAction.class.getDeclaredMethod(
                "generateExtensionMessages", ConnectionEndType.class, State.class);
        generate.setAccessible(true);
        ExtensionMessage extension = (ExtensionMessage) generate.invoke(action, null, new State());
        byte[] encoded = extension.getExtensionBytes().getValue();
        check(encoded.length == 568, "ECH extension must be 568 bytes including its header");
        check(Arrays.equals(Arrays.copyOfRange(encoded, 0, 4),
                        new byte[] {(byte) 0xfe, 0x0d, 0x02, 0x34}),
                "ECH type and extension length changed");
        check(Arrays.equals(Arrays.copyOfRange(encoded, 4, encoded.length), body),
                "Retry configuration body changed during serialization");
        EncryptedExtensionsMessage encryptedExtensions = new EncryptedExtensionsMessage();
        encryptedExtensions.addExtension(extension);
        encryptedExtensions.setExtensionBytes(encoded);
        encryptedExtensions.setExtensionsLength(encoded.length);
        byte[] vector = new EncryptedExtensionsSerializer(encryptedExtensions)
                .serializeHandshakeMessageContent();
        check(vector.length == 570, "EncryptedExtensions vector must be 570 bytes");
        String digest = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(vector));
        check(digest.equals("d07775efdc519ca96f68258d215941c4b935a28c4d9e05d2d9b8a248fc336a64"),
                "Rebuilt extension vector must match the original fixture bytes");

        String reference = Files.readString(fixture.resolve("assumed_scenario.tester_scenario"));
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(reference))));
        Node node = new Node();
        node.setMode("server");
        node.setIp("127.0.0.1");
        node.setPort(4433);
        ScenarioTransformVisitor visitor = new ScenarioTransformVisitor();
        visitor.setNodes(List.of(node));
        String generated = visitor.visit(parser.program());
        check(parser.getNumberOfSyntaxErrors() == 0,
                "Reference scenario must parse with buildRetryConfigExtension");
        check(generated.contains("session.buildRetryConfigExtension(\"N1 . SI\", "),
                "Reference scenario did not route the ECH retry builder");
        Path directory = Files.createTempDirectory("cve-2026-3849-scen-");
        Path source = directory.resolve("RetryScenarioCompilation.java");
        Files.writeString(source,
                "import mta.maude.constant.*;\n"
                        + "import mta.protocol.*;\n"
                        + "import mta.scenario.session.TLSSession;\n"
                        + "public class RetryScenarioCompilation {\n"
                        + "  void build(TLSSession session) {\n"
                        + generated
                        + "  }\n"
                        + "}\n");
        int exit = ToolProvider.getSystemJavaCompiler().run(null, null, null,
                "-proc:none", "-encoding", "UTF-8",
                "-classpath", System.getProperty("java.class.path"),
                "-d", directory.toString(), source.toString());
        check(exit == 0, "Reference scenario transformed to uncompilable Java");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
