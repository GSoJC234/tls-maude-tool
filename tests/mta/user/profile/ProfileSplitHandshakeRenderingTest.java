package mta.user.profile;

import mta.maude.module.renderer.TlsConfigurationRenderer;

public final class ProfileSplitHandshakeRenderingTest {
    private ProfileSplitHandshakeRenderingTest() {}

    private static TLSProfiles profiles(String clientSplit, String serverSplit) {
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
                """.formatted(clientSplit.indent(4), serverSplit.indent(4)));
    }

    public static void main(String[] args) {
        String rendered = new TlsConfigurationRenderer().render(profiles(
                "splitHandshake: client-hello(10)\n",
                "splitHandshake: server-hello(4)\n"));
        if (!rendered.contains("isplitHandshake(N1 . CI, client-hello, 10)")) {
            throw new AssertionError("Client split setting was not rendered: " + rendered);
        }
        if (!rendered.contains("isplitHandshake(N2 . SI, server-hello, 4)")) {
            throw new AssertionError("Server split setting was not rendered: " + rendered);
        }
        if (new TlsConfigurationRenderer().render(profiles("", "")).contains("isplitHandshake(")) {
            throw new AssertionError("An omitted split setting must use the model default");
        }

        for (String invalid : new String[] {
                "splitHandshake: key-update-request(1)\n",
                "splitHandshake: client-hello()\n",
                "splitHandshake: client-hello(99999999999999999999)\n"
        }) {
            try {
                new TlsConfigurationRenderer().render(profiles(invalid, ""));
                throw new AssertionError("Accepted invalid split setting: " + invalid);
            } catch (IllegalArgumentException expected) {
                if (!expected.getMessage().contains("splitHandshake")) {
                    throw expected;
                }
            }
        }
    }
}
