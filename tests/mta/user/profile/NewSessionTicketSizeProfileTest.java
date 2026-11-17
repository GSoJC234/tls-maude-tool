package mta.user.profile;

import java.nio.file.Path;

/** NewSessionTicket uses the model default; its size is not a TLSProfile setting. */
public final class NewSessionTicketSizeProfileTest {
    private NewSessionTicketSizeProfileTest() {}

    public static void main(String[] args) {
        TLSProfileLoader loader = new TLSProfileLoader();
        checkFixtureHasNoSizeField(loader,
                "tests/fixtures/old/cve-2022-38153/tlsprofile.dsl");
        checkFixtureHasNoSizeField(loader,
                "tests/fixtures/papers/dy-fuzzer/table2-5/tlsprofile.dsl");
        checkRejected(loader, "32");
        checkRejected(loader, "byte(0x20)");
    }

    private static void checkFixtureHasNoSizeField(TLSProfileLoader loader, String fixture) {
        TLSProfiles profiles = loader.loadTLSProfiles(Path.of(fixture));
        check(!profiles.getTester().getRawFields().containsKey("NewSessionTicketSize"),
                fixture + " must use the default NewSessionTicket size");
    }

    private static void checkRejected(TLSProfileLoader loader, String value) {
        try {
            loader.loadTLSProfileFromString("""
                    TLSProfiles:
                      tester:
                        TestRole: Tester
                        TLSRole: Server
                        CACertificateType: rsa
                        CertificateType: rsa
                        PrivateKeyType: rsa
                        CertificateSignatureAlgorithm: {rsa,sha256}
                        NewSessionTicketSize: %s
                    """.formatted(value));
            throw new AssertionError("TLSProfiles must not accept NewSessionTicketSize: " + value);
        } catch (IllegalArgumentException expected) {
            // A legacy byte() spelling can fail lexically before field validation.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
