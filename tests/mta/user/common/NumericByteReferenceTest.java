package mta.user.common;

import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.GeneratedTestModuleRenderer;
import mta.scenario.antlr.ScenarioLexer;
import mta.scenario.antlr.ScenarioParser;
import mta.scenario.antlr.ScenarioTransformVisitor;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.profile.TLSProfileLoader;
import mta.user.scenario.ScenarioSpecLoader;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

import java.util.Arrays;

/** Numeric references must identify the same bytes from DSL through scen execution. */
public final class NumericByteReferenceTest {
    public static void main(String[] args) {
        GeneratedTestModuleSpec spec = new GeneratedTestModuleSpec();
        spec.setTlsProfiles(new TLSProfileLoader().loadTLSProfilesFromString("""
                TLSProfiles:
                  tester:
                    TestRole: Tester
                    TLSRole: Client
                    CACertificateType: rsa
                    CertificateType: rsa
                    PrivateKeyType: rsa
                    CertificateSignatureAlgorithm: {rsa,sha256}
                    CipherSuites: byte("0041")
                  target:
                    TestRole: Target
                    TLSRole: Server
                    LibraryName: "gnuTLS"
                    LibraryPath: "/bin/true"
                    CACertificateType: rsa
                    CertificateType: rsa
                    PrivateKeyType: rsa
                    CertificateSignatureAlgorithm: {rsa,sha256}
                """));
        spec.setBehaviorDeviationSpecification(new BehaviorSpecLoader().loadBehaviorDeviationSpecificationFromString("""
                BehaviorDeviationSpecification:
                  - BehaviorId: deviation1
                    Conditions: ruleLabel = buildClientHello and node = client
                    Modifications: setM(sessionId, invalidByte("ff"))
                """));
        spec.setScenarioSpec(new ScenarioSpecLoader().loadScenarioSpecFromString(
                "ScenarioProperty: any\n"));
        ByteReferenceRegistry refs = ByteReferenceRegistry.lower(spec);
        spec.setByteReferences(refs);
        if (!Arrays.equals(new byte[] {0, 0x41}, refs.resolve("0", false))) {
            throw new AssertionError("numeric ID 0 lost profile bytes");
        }
        if (!Arrays.equals(new byte[] {(byte) 0xff}, refs.resolve("1", true))) {
            throw new AssertionError("numeric ID 1 lost invalid bytes");
        }
        String scen = "v[0] := byteRef(0);\nv[1] := invalidByteRef(1);\n";
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(scen))));
        String java = new ScenarioTransformVisitor().visit(parser.program());
        if (parser.getNumberOfSyntaxErrors() != 0 || !java.contains("session.byteRef(\"0\", false)")
                || !java.contains("session.byteRef(\"1\", true)")) {
            throw new AssertionError("scen did not preserve numeric byte IDs");
        }
        ScenarioLexer legacyLexer = new ScenarioLexer(CharStreams.fromString("v[0] := byteRef(B0);\n"));
        legacyLexer.removeErrorListeners();
        ScenarioParser legacyParser = new ScenarioParser(new CommonTokenStream(legacyLexer));
        legacyParser.removeErrorListeners();
        legacyParser.program();
        if (legacyParser.getNumberOfSyntaxErrors() == 0) {
            throw new AssertionError("legacy B-prefixed byte IDs must be rejected");
        }
        try {
            refs.resolve("B0", false);
            throw new AssertionError("registry accepted a legacy B-prefixed byte ID");
        } catch (IllegalArgumentException expected) {
            // Numeric byte IDs are the only accepted form.
        }
        if (new GeneratedTestModuleRenderer().render(spec).contains("ByteRefId")) {
            throw new AssertionError("generated module still declares ByteRefId");
        }
    }
}
