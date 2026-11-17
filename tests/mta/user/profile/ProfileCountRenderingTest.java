package mta.user.profile;

import mta.maude.module.renderer.TlsConfigurationRenderer;

import java.util.List;

public final class ProfileCountRenderingTest {
    private static final List<String> COUNT_FIELDS = List.of(
            "newSessionTicketCount", "keyUpdateCount", "postHandshakeCount", "applicationDataCount");

    private ProfileCountRenderingTest() {}

    private static TLSProfiles profiles(String clientFields, String serverFields) {
        return new TLSProfileLoader().loadTLSProfilesFromString("""
                TLSProfiles:
                  tester:
                    TestRole: Tester
                    TLSRole: Client
                    CACertificateType: rsa
                    CertificateType: rsa
                    PrivateKeyType: rsa
                    CertificateSignatureAlgorithm: {rsa,sha256}
                    Version: TLS13
                %s
                  target:
                    TestRole: Target
                    TLSRole: Server
                    LibraryName: "openSSL"
                    LibraryPath: "/bin/true"
                    CACertificateType: rsa
                    CertificateType: rsa
                    PrivateKeyType: rsa
                    CertificateSignatureAlgorithm: {rsa,sha256}
                    Version: TLS13
                %s
                """.formatted(clientFields.indent(4), serverFields.indent(4)));
    }

    public static void main(String[] args) {
        String rendered = new TlsConfigurationRenderer().render(profiles("""
                newSessionTicketCount: 1
                keyUpdateCount: 2
                postHandshakeCount: 3
                applicationDataCount: 0004
                """, """
                newSessionTicketCount: 5
                keyUpdateCount: 6
                postHandshakeCount: 7
                applicationDataCount: 123456789012345678901234567890
                """));
        for (String expected : List.of(
                "iNthNewSessionTicket(N1 . CI, 1)",
                "iNthKeyUpdate(N1 . CI, 2)",
                "iNthPostHandshakeAuth(N1 . CI, 3)",
                "iNthApplicationData(N1 . CI, 4)",
                "iNthNewSessionTicket(N2 . SI, 5)",
                "iNthKeyUpdate(N2 . SI, 6)",
                "iNthPostHandshakeAuth(N2 . SI, 7)",
                "iNthApplicationData(N2 . SI, 123456789012345678901234567890)")) {
            if (!rendered.contains(expected)) throw new AssertionError("Missing " + expected + " in " + rendered);
        }

        String omitted = new TlsConfigurationRenderer().render(profiles("", ""));
        if (omitted.contains("iNth")) throw new AssertionError("Unspecified counts must stay unlimited: " + omitted);

        String disabled = new TlsConfigurationRenderer().render(profiles("""
                postHandshakeCount: 0
                applicationDataCount: 000
                """, """
                postHandshakeCount: 000
                applicationDataCount: 0
                """));
        for (String expected : List.of(
                "iNthPostHandshakeAuth(N1 . CI, 0)",
                "iNthApplicationData(N1 . CI, 0)",
                "iNthPostHandshakeAuth(N2 . SI, 0)",
                "iNthApplicationData(N2 . SI, 0)")) {
            if (!disabled.contains(expected)) throw new AssertionError("Missing " + expected + " in " + disabled);
        }

        for (String field : COUNT_FIELDS) {
            for (String value : List.of("true", "[]", "[1,2]", "0x1", "byte(0x01)")) {
                try {
                    profiles(field + ": " + value + "\n", "");
                    throw new AssertionError(field + " accepted invalid count " + value);
                } catch (IllegalArgumentException expected) {
                    if (!expected.getMessage().contains(field)) throw expected;
                }
            }
        }
        for (String field : List.of("newSessionTicketCount", "keyUpdateCount")) {
            for (String value : List.of("0", "000")) {
                try {
                    profiles(field + ": " + value + "\n", "");
                    throw new AssertionError(field + " accepted zero count " + value);
                } catch (IllegalArgumentException expected) {
                    if (!expected.getMessage().contains(field)) throw expected;
                }
            }
        }
    }
}
