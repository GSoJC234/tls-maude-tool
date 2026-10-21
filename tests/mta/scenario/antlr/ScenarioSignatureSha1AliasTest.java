package mta.scenario.antlr;

import mta.maude.constant.SignatureAlgorithm;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;

/** SHA-1 terms emitted by the Maude constant renderer must parse as scen input. */
public final class ScenarioSignatureSha1AliasTest {
    private ScenarioSignatureSha1AliasTest() {}

    public static void main(String[] args) {
        assertAlias("rsa", SignatureAlgorithm.RSA_SHA1);
        assertAlias("ecdsa", SignatureAlgorithm.ECDSA_SHA1);
        assertAlias("dsa", SignatureAlgorithm.DSA_SHA1);
        assertAlias("anon", SignatureAlgorithm.ANON_SHA);
    }

    private static void assertAlias(String wireSignature, SignatureAlgorithm expected) {
        String canonical = transform(expected.maudeTerm());
        String legacy = transform("{" + wireSignature + ",sha}");
        if (!canonical.equals(legacy) || !canonical.contains("SignatureAlgorithm." + expected.name())) {
            throw new AssertionError("SHA-1 scen alias mismatch for " + expected + ": " + canonical);
        }
    }

    private static String transform(String term) {
        String source = "v[0] := buildCertificateVerify(N1 . CI, c[certificate-verify], c["
                + term + "], v[1]);";
        ScenarioParser parser = new ScenarioParser(new CommonTokenStream(
                new ScenarioLexer(CharStreams.fromString(source))));
        String transformed = new ScenarioTransformVisitor().visit(parser.program());
        if (parser.getNumberOfSyntaxErrors() != 0) {
            throw new AssertionError("Failed to parse " + term);
        }
        return transformed;
    }
}
