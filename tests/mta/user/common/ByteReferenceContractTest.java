package mta.user.common;

import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.GeneratedTestModuleRenderer;
import mta.maude.module.UserScenarioModuleBuilder;
import mta.maude.module.renderer.BehaviorDeviationSpecificationRenderer;
import mta.main.Main;
import mta.scenario.antlr.ScenarioLexer;
import mta.scenario.antlr.ScenarioParser;
import mta.scenario.antlr.ScenarioTransformVisitor;
import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorModificationSpec;
import mta.user.behavior.BehaviorSpec;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileLoader;
import mta.user.profile.TLSProfileValueNormalizer;
import mta.user.profile.TLSProfiles;
import mta.user.scenario.ScenarioSpec;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Standalone regression checks for opaque byte values; no Maude executable is needed. */
public final class ByteReferenceContractTest {
    private ByteReferenceContractTest() { }

    public static void main(String[] args) throws Exception {
        testUserAssertionAndHexSyntax();
        testEveryProfileValuePositionCanBeLowered();
        testProfileRejectsInvalidByte();
        testModuleWithoutBehaviorDeviation();
        testGenerateUserCliWithoutBehaviorDeviation();
        testMixedNormalization();
        testClientKeyExchangeWireFields();
        testExternalPskKeyAndWireIdentity();
        testExpandedIdsAndOpaqueModule();
        testScenarioReferenceValidation();
        testAssumedScenarioDirectBinding();
        testScenarioReferenceTransformation();
    }

    private static void testUserAssertionAndHexSyntax() {
        UserTerm.Call valid = byteCall("byte", "0041");
        UserTerm.Call invalid = byteCall("invalidByte", "0041");
        assertBytes(new byte[] {0, 0x41}, ByteValueSyntax.parse(valid).bytes());
        assertBytes(new byte[] {0, 0x41}, ByteValueSyntax.parse(invalid).bytes());
        check(!ByteValueSyntax.parse(valid).invalid(), "byte must not be tagged invalid");
        check(ByteValueSyntax.parse(invalid).invalid(),
                "invalidByte is a user assertion, even when its bytes are ordinary ASCII");
        expectIllegal(() -> ByteValueSyntax.parse(byteCall("byte", "0")));
        expectIllegal(() -> ByteValueSyntax.parse(byteCall("byte", "zz")));
        expectIllegal(() -> new UserTerm.Call("repeatByte",
                List.of(new UserTerm.Atom("0"), new UserTerm.Atom("16"))));
    }

    private static void testEveryProfileValuePositionCanBeLowered() throws Exception {
        Path dir = Files.createTempDirectory("mta-all-byte-profile-");
        Path profile = dir.resolve("profile.dsl");
        Files.writeString(profile, """
                TLSProfiles:
                  tester:
                    TestRole: byte("01")
                    TLSRole: byte("02")
                    CACertificateType: byte("03")
                    CertificateType: byte("04")
                    PrivateKeyType: byte("05")
                    CertificateSignatureAlgorithm: byte("06")
                    Version: byte("07")
                    CipherSuites: [byte("08"), byte("09")]
                    SupportedGroups: [secp256r1, byte("0a")]
                    Renegotiation: byte("0b")
                    Port: byte("0c")
                    UnmodeledValue: byte("0d")
                  target:
                    TestRole: Target
                    TLSRole: Server
                    LibraryName: byte("0e")
                    LibraryPath: byte("0f")
                    CACertificateType: ecdsa
                    CertificateType: ecdsa
                    PrivateKeyType: ecdsa
                    CertificateSignatureAlgorithm: {ecdsa,sha256}
                """);
        GeneratedTestModuleSpec spec = new GeneratedTestModuleSpec();
        spec.setTlsProfiles(new TLSProfileLoader().loadTLSProfiles(profile));
        spec.setBehaviorDeviationSpecification(new BehaviorDeviationSpecification());
        ByteReferenceRegistry registry = ByteReferenceRegistry.lower(spec);
        check(registry.entries().size() == 15, "each byte value position needs its own binding");
        for (TLSProfile tlsProfile : spec.getTlsProfiles().getProfiles().values()) {
            for (List<UserTerm> values : tlsProfile.getRawFields().values()) {
                for (UserTerm value : values) {
                    check(!ByteValueSyntax.containsByteValue(value),
                            "lowered TLSProfile still contains raw byte syntax: " + value.source());
                }
            }
        }
        check("byteRef(B8)".equals(spec.getTlsProfiles().getTester()
                        .getRawFields().get("CipherSuites").get(1).source()),
                "TLSProfile byte values must retain the valid constructor");
    }

    private static void testProfileRejectsInvalidByte() throws Exception {
        Path dir = Files.createTempDirectory("mta-profile-invalid-byte-");
        Path scalar = writeOrdinaryProfile(dir.resolve("scalar.dsl"),
                "    UnmodeledValue: invalidByte(\"00\")\n", "");
        Path nested = writeOrdinaryProfile(dir.resolve("nested.dsl"),
                "    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA, invalidByte(\"00\")]\n", "");
        TLSProfileLoader loader = new TLSProfileLoader();
        expectIllegal(() -> loader.loadTLSProfiles(scalar));
        expectIllegal(() -> loader.loadTLSProfiles(nested));
    }

    private static void testModuleWithoutBehaviorDeviation() throws Exception {
        Path dir = Files.createTempDirectory("mta-profile-only-module-");
        writeOrdinaryProfile(dir.resolve("tlsprofile.dsl"),
                "    ExternalPSKKey: byte(\"0041\")\n", "");
        Files.writeString(dir.resolve("scenario.dsl"), "ScenarioProperty: any\n");
        GeneratedTestModuleSpec spec = new UserScenarioModuleBuilder().fromDirectory(dir);
        check(spec.getBehaviorDeviationSpecification().getBehaviorSpecs().isEmpty(),
                "Missing BehaviorDeviation must produce an empty specification");
        assertBytes(new byte[] {0, 0x41}, spec.getByteReferences().resolve("B0", false));
    }

    private static void testGenerateUserCliWithoutBehaviorDeviation() throws Exception {
        Path dir = Files.createTempDirectory("mta-profile-only-cli-");
        Path profile = writeOrdinaryProfile(dir.resolve("tlsprofile.dsl"),
                "    CipherSuites: byte(\"0041\")\n", "");
        Path scenario = dir.resolve("scenario.dsl");
        Files.writeString(scenario, "ScenarioProperty: any\n");

        // A stub is sufficient here: the CLI must generate its module and pass it
        // to Maude before the returned result is extracted.
        Path maude = dir.resolve("maude-stub");
        Files.writeString(maude, "#!/bin/sh\ncat >/dev/null\nprintf 'result List{Scen}: []\\n'\n");
        check(maude.toFile().setExecutable(true), "could not make Maude stub executable");

        for (String mode : List.of("--generate-user", "--generate")) {
            Path output = dir.resolve(mode.substring(2));
            Main.main(new String[] {mode, profile.toString(), "--no-deviation", scenario.toString(),
                    output.toString(), maude.toString()});
            String module = Files.readString(output.resolve("generated-scenario.maude"));
            check(module.contains("byteRef(B0)") && module.contains("TLSProfile.tester.CipherSuites"),
                    mode + " lost the profile byte reference");
            check(module.contains(" = empty ."), mode + " did not produce an empty deviation set");
        }
    }

    private static void testMixedNormalization() {
        UserTerm.Call ref = new UserTerm.Call("byteRef", List.of(new UserTerm.Atom("B0")));
        List<UserTerm> normalized = TLSProfileValueNormalizer.toMaudeTerms("CipherSuites",
                List.of(new UserTerm.Atom("TLS_RSA_WITH_AES_128_CBC_SHA"), ref));
        check("TLS-RSA-WITH-AES-128-CBC-SHA".equals(normalized.get(0).source()),
                "ordinary sibling in a mixed profile list was not normalized");
        check("byteRef(B0)".equals(normalized.get(1).source()),
                "opaque sibling in a mixed profile list changed");
        expectIllegal(() -> TLSProfileValueNormalizer.toMaudeTerms("Version",
                List.of(new UserTerm.Atom("TLS13"), ref)));

        BehaviorSpec behavior = new BehaviorSpec();
        behavior.setBehaviorId("mixedValues");
        behavior.setActionCondition(new ActionExpression.Atom("event", new UserTerm.Atom("send")));
        behavior.setModificationSpecs(List.of(new BehaviorModificationSpec.SetMessage(
                new UserTerm.Atom("cipherSuites"), new UserTerm.ListTerm(List.of(
                new UserTerm.Atom("TLS_RSA_WITH_AES_128_CBC_SHA"), ref)))));
        BehaviorDeviationSpecification deviations = new BehaviorDeviationSpecification();
        deviations.addBehaviorSpec(behavior);
        String rendered = new BehaviorDeviationSpecificationRenderer().render(deviations);
        check(rendered.contains("TLS-RSA-WITH-AES-128-CBC-SHA"),
                "ordinary sibling in a mixed BehaviorDeviation list was not normalized");
        check(rendered.contains("byteRef(B0)"), "BehaviorDeviation byte reference was changed");
    }

    private static void testClientKeyExchangeWireFields() throws Exception {
        List<UserTerm> rsaPskSuites = TLSProfileValueNormalizer.toMaudeTerms("CipherSuites",
                List.of(new UserTerm.Atom("TLS_RSA_PSK_WITH_AES_128_CBC_SHA")));
        check("TLS-RSA-PSK-WITH-AES-128-CBC-SHA".equals(rsaPskSuites.get(0).source()),
                "RSA-PSK TLSProfile suite did not normalize for scen generation");
        Path dir = Files.createTempDirectory("mta-cke-byte-fields-");
        Path profile = writeOrdinaryProfile(dir.resolve("profile.dsl"), "", "");
        Path behavior = dir.resolve("behavior.dsl");
        Files.writeString(behavior, """
                BehaviorDeviationSpecification:
                  - BehaviorId: shortRsaCiphertext
                    Conditions: event = send
                    Modifications: setM(encryptedPreMasterSecret, invalidByte("00"))
                  - BehaviorId: nulPskIdentity
                    Conditions: event = send
                    Modifications: setM(pskIdentity, invalidByte("616c6963650061646d696e"))
                """);
        GeneratedTestModuleSpec spec = new GeneratedTestModuleSpec();
        spec.setTlsProfiles(new TLSProfileLoader().loadTLSProfiles(profile));
        spec.setBehaviorDeviationSpecification(new BehaviorSpecLoader()
                .loadBehaviorDeviationSpecification(behavior));
        ByteReferenceRegistry registry = ByteReferenceRegistry.lower(spec);
        check(registry.entries().size() == 2, "both CKE wire values need separate byte bindings");
        assertBytes(new byte[] {0}, registry.resolve("B0", true));
        assertBytes(new byte[] {'a', 'l', 'i', 'c', 'e', 0, 'a', 'd', 'm', 'i', 'n'},
                registry.resolve("B1", true));
        expectIllegal(() -> registry.resolve("B0", false));

        String rendered = new BehaviorDeviationSpecificationRenderer()
                .render(spec.getBehaviorDeviationSpecification());
        check(rendered.contains("setM(#encryptedPreMasterSecret, mv[invalidByteRef(B0)])"),
                "encrypted RSA ciphertext was not rendered as its own wire field");
        check(rendered.contains("setM(#pskIdentity, mv[invalidByteRef(B1)])"),
                "RSA-PSK identity was not rendered as its own wire field");
        check(!rendered.contains("#clientPMSParam") && !rendered.contains("616c6963650061646d696e"),
                "CKE wire fields were conflated with the premaster secret or leaked bytes");

        BehaviorDeviationSpecification aliases = new BehaviorSpecLoader()
                .loadBehaviorDeviationSpecificationFromString("""
                        BehaviorDeviationSpecification:
                          - BehaviorId: ckeFieldAliases
                            Conditions: event = send
                            Modifications: setM(encrypted-pre-master-secret, invalidByte("00")) and setM(psk-identity, invalidByte("616c6963650061646d696e"))
                        """);
        GeneratedTestModuleSpec aliasSpec = new GeneratedTestModuleSpec();
        aliasSpec.setTlsProfiles(new TLSProfileLoader().loadTLSProfiles(profile));
        aliasSpec.setBehaviorDeviationSpecification(aliases);
        ByteReferenceRegistry.lower(aliasSpec);
        String aliasRendered = new BehaviorDeviationSpecificationRenderer()
                .render(aliasSpec.getBehaviorDeviationSpecification());
        check(aliasRendered.contains("setM(#encryptedPreMasterSecret, mv[invalidByteRef(B0)])")
                        && aliasRendered.contains("setM(#pskIdentity, mv[invalidByteRef(B1)])"),
                "scen selector spellings must map to the same distinct message fields");
    }

    private static void testExternalPskKeyAndWireIdentity() throws Exception {
        Path dir = Files.createTempDirectory("mta-rsa-psk-byte-refs-");
        Path profile = writeOrdinaryProfile(dir.resolve("profile.dsl"),
                "    ExternalPSKKey: byte(\"01020304\")\n", "");
        Path behavior = dir.resolve("behavior.dsl");
        Files.writeString(behavior, """
                BehaviorDeviationSpecification:
                  - BehaviorId: nulPskIdentity
                    Conditions: event = send
                    Modifications: setM(pskIdentity, invalidByte("616c6963650061646d696e"))
                """);
        String scen = "v[5] := buildClientKeyExchange(N1 . CI, c[client-key-exchange], "
                + "v[1], v[2], byteRef(B0), invalidByteRef(B1));\n";
        ByteReferenceRegistry registry = ByteReferenceRegistry.forScenario(
                scen, profile, behavior, null);
        assertBytes(new byte[] {1, 2, 3, 4}, registry.resolve("B0", false));
        assertBytes(new byte[] {'a', 'l', 'i', 'c', 'e', 0, 'a', 'd', 'm', 'i', 'n'},
                registry.resolve("B1", true));
        expectIllegal(() -> registry.resolve("B0", true));
        expectIllegal(() -> registry.resolve("B1", false));
    }

    private static void testExpandedIdsAndOpaqueModule() throws Exception {
        Path dir = Files.createTempDirectory("mta-byte-registry-");
        Path profile = writeOrdinaryProfile(dir.resolve("profile.dsl"), """
                    CipherSuites: [TLS_RSA_WITH_AES_128_CBC_SHA, byte("00cafebabe55")]
                """, "");
        Path behavior = writeBehavior(dir.resolve("behavior.dsl"));
        ByteReferenceRegistry first = ByteReferenceRegistry.fromSources(profile, behavior, null);
        ByteReferenceRegistry second = ByteReferenceRegistry.fromSources(profile, behavior, null);
        check(first.entries().size() == 3, "profile plus two expanded behavior instances expected");
        check(first.entries().keySet().equals(second.entries().keySet()), "byte IDs changed across loads");
        for (String id : first.entries().keySet()) {
            ByteReferenceRegistry.Entry left = first.entries().get(id);
            ByteReferenceRegistry.Entry right = second.entries().get(id);
            check(left.invalid() == right.invalid() && left.location().equals(right.location()),
                    "byte binding metadata changed across loads: " + id);
            assertBytes(left.bytes(), right.bytes());
        }
        check(first.entries().get("B1").location().contains("[0]"),
                "first parameter instance is not located after expansion");
        check(first.entries().get("B2").location().contains("[1]"),
                "second parameter instance is not located after expansion");
        check(!first.entries().get("B1").invalid() && first.entries().get("B2").invalid(),
                "expanded instances lost byte vs invalidByte distinction");

        GeneratedTestModuleSpec spec = new GeneratedTestModuleSpec();
        spec.setTlsProfiles(new TLSProfileLoader().loadTLSProfiles(profile));
        spec.setBehaviorDeviationSpecification(new BehaviorSpecLoader()
                .loadBehaviorDeviationSpecification(behavior));
        spec.setByteReferences(ByteReferenceRegistry.lower(spec));
        ScenarioSpec scenarioProperty = new ScenarioSpec();
        scenarioProperty.setCurrentScenarioProperty(new ScenarioExpression.RawMaude("any"));
        spec.setScenarioSpec(scenarioProperty);
        String module = new GeneratedTestModuleRenderer().render(spec);
        check(module.contains("byteRef(B0)"), "generated Maude module lost a valid byte reference");
        check(module.contains("invalidByteRef(B2)"),
                "generated Maude module lost the asserted invalid reference");
        check(!module.contains("cafebabe") && !module.contains("00aa"),
                "generated Maude module exposes the source byte sequence");
    }

    private static void testScenarioReferenceTransformation() {
        String scen = "v[1] := buildApplicationData(N1 . CI, byteRef(B0));\n"
                + "v[2] := buildApplicationData(N1 . CI, invalidByteRef(B1));\n";
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scen))));
        String generatedJava = new ScenarioTransformVisitor().visit(parser.program());
        check(parser.getNumberOfSyntaxErrors() == 0, "scen parser rejected byte references");
        check(generatedJava.contains("session.byteRef(\"B0\", false)"),
                "scen translator lost the valid reference");
        check(generatedJava.contains("session.byteRef(\"B1\", true)"),
                "scen translator lost the invalid reference");
        ScenarioParser assignmentParser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString("v[0] := byteRef(B0);\n"))));
        String assignmentJava = new ScenarioTransformVisitor().visit(assignmentParser.program());
        check(assignmentParser.getNumberOfSyntaxErrors() == 0
                        && assignmentJava.contains("Variable v0 = session.byteRef(\"B0\", false)"),
                "scen translator rejected a byte reference assignment");
        ScenarioParser wrappedParser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(
                        "v[1] := buildApplicationData(N1 . CI, c[byteRef(B0)]);\n"))));
        String wrappedJava = new ScenarioTransformVisitor().visit(wrappedParser.program());
        check(wrappedParser.getNumberOfSyntaxErrors() == 0
                && wrappedJava.contains("session.byteRef(\"B0\", false)"),
                "scen translator rejected a sole c[byteRef] compatibility wrapper");
        ScenarioParser mixedParser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(
                        "v[1] := addSupportedGroupExtension(N1 . CI, c[valid], v[0], c[secp256r1 byteRef(B0)]);\n"))));
        String mixedJava = new ScenarioTransformVisitor().visit(mixedParser.program());
        check(mixedParser.getNumberOfSyntaxErrors() == 0
                        && mixedJava.contains("session.wireValueList(")
                        && mixedJava.contains("session.constant(NamedGroup.SECP256R1)")
                        && mixedJava.contains("session.byteRef(\"B0\", false)"),
                "scen translator rejected a mixed constant/byteRef wire list");
    }

    private static void testAssumedScenarioDirectBinding() throws Exception {
        Path dir = Files.createTempDirectory("mta-assumed-scen-bytes-");
        Path profile = writeOrdinaryProfile(dir.resolve("profile.dsl"),
                "    CipherSuites: byte(\"0041\")\n", "");
        Path behavior = writeBehavior(dir.resolve("behavior.dsl"));
        String scen = "v[1] := buildApplicationData(N1 . CI, byteRef(B0));\n";
        ByteReferenceRegistry registry = ByteReferenceRegistry.forScenario(
                scen, profile, behavior, null);
        assertBytes(new byte[] {0, 0x41}, registry.resolve("B0", false));
        ByteReferenceRegistry profileOnly = ByteReferenceRegistry.forScenario(
                scen, profile, null, null);
        assertBytes(new byte[] {0, 0x41}, profileOnly.resolve("B0", false));
        check(profileOnly.entries().size() == 1,
                "TLSProfile byte values must not require a BehaviorDeviation file");
        check(ByteReferenceRegistry.forScenario("v[1] := close(N1 . CI);", null, null, null) == null,
                "Scen without byte references must not require the DSL inputs");
        expectIllegal(() -> ByteReferenceRegistry.forScenario(scen, null, behavior, null));
    }

    private static void testScenarioReferenceValidation() throws Exception {
        Path dir = Files.createTempDirectory("mta-byte-ref-validation-");
        Path profile = writeOrdinaryProfile(dir.resolve("profile.dsl"),
                "    CipherSuites: byte(\"00cafebabe55\")\n", "");
        Path behavior = writeBehavior(dir.resolve("behavior.dsl"));
        String scen = "v[1] := buildApplicationData(N1 . CI, byteRef(B0));\n";
        ByteReferenceRegistry registry = ByteReferenceRegistry.forScenario(
                scen, profile, behavior, null);
        check(registry.entries().size() == 3, "DSL inputs did not reconstruct byte bindings");
        expectIllegal(() -> ByteReferenceRegistry.forScenario(
                "v[1] := buildApplicationData(N1 . CI, invalidByteRef(B0));\n",
                profile, behavior, null));
        expectIllegal(() -> ByteReferenceRegistry.forScenario(
                "v[1] := buildApplicationData(N1 . CI, byteRef(B999));\n",
                profile, behavior, null));
        expectIllegal(() -> ByteReferenceRegistry.forScenario(
                "v[1] := buildApplicationData(N1 . CI, byteRef(Bx));\n",
                profile, behavior, null));

        Files.writeString(profile, Files.readString(profile).replace("00cafebabe55", "00cafebabe56"));
        ByteReferenceRegistry rebound = ByteReferenceRegistry.forScenario(
                scen, profile, behavior, null);
        assertBytes(new byte[] {0, (byte) 0xca, (byte) 0xfe, (byte) 0xba,
                (byte) 0xbe, 0x56}, rebound.resolve("B0", false));
    }

    private static Path writeOrdinaryProfile(Path path, String testerExtra, String targetExtra)
            throws Exception {
        Files.writeString(path, """
                TLSProfiles:
                  tester:
                    TestRole: Tester
                    TLSRole: Client
                    CACertificateType: ecdsa
                    CertificateType: ecdsa
                    PrivateKeyType: ecdsa
                    CertificateSignatureAlgorithm: {ecdsa,sha256}
                """ + testerExtra + """
                  target:
                    TestRole: Target
                    TLSRole: Server
                    LibraryPath: "/bin/true"
                    CACertificateType: ecdsa
                    CertificateType: ecdsa
                    PrivateKeyType: ecdsa
                    CertificateSignatureAlgorithm: {ecdsa,sha256}
                """ + targetExtra);
        return path;
    }

    private static Path writeBehavior(Path path) throws Exception {
        Files.writeString(path, """
                BehaviorDeviationSpecification:
                  - BehaviorId: bytesAfterExpansion
                    Parameters: payload
                    Conditions: event = send
                    Modifications: setM(random, $payload)
                    ParameterInstances:
                      - $payload: byte("00aa")
                      - $payload: invalidByte("00aa")
                """);
        return path;
    }

    private static UserTerm.Call byteCall(String name, String hex) {
        return new UserTerm.Call(name, List.of(new UserTerm.StringLiteral(hex)));
    }

    private static void assertBytes(byte[] expected, byte[] actual) {
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError("Byte mismatch: " + Arrays.toString(actual));
        }
    }

    private static void expectIllegal(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected IllegalArgumentException");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
