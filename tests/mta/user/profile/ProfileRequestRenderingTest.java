package mta.user.profile;

import mta.maude.module.renderer.TlsConfigurationRenderer;
import mta.user.common.ByteValueSyntax;
import mta.user.common.UserTerm;
import java.util.Arrays;
import java.util.List;

public final class ProfileRequestRenderingTest {
    private static TLSProfiles profiles(String version, String fields) {
        return profiles(version, fields, "");
    }

    private static TLSProfiles profiles(String version, String clientFields, String serverFields) {
        return new TLSProfileLoader().loadTLSProfilesFromString("""
                TLSProfiles:
                  tester:
                    TestRole: Tester
                    TLSRole: Client
                    CACertificateType: rsa
                    CertificateType: rsa
                    PrivateKeyType: rsa
                    CertificateSignatureAlgorithm: {rsa,sha256}
                    Version: %s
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
                    Version: %s
                %s
                """.formatted(version, clientFields.indent(4), version, serverFields.indent(4)));
    }

    public static void main(String[] args) {
        TLSProfiles profiles = profiles("TLS13", """
                SessionTicket: true
                resumption3: true
                """);
        String rendered = new TlsConfigurationRenderer().render(profiles);
        for (String expected : List.of("isessionTicket(N1 . CI)")) {
            if (!rendered.contains(expected)) throw new AssertionError(rendered);
        }
        if (rendered.contains("iresumption3")) throw new AssertionError("unsupported model token: " + rendered);
        if (new TlsConfigurationRenderer().render(profiles("TLS12", "resumption2: true\n"))
                .contains("iresumption2")) throw new AssertionError("unsupported model token");
        String ticketRequests = new TlsConfigurationRenderer().render(profiles("TLS12",
                "SessionTicket: true\n", "SessionTicket: true\n"));
        if (!ticketRequests.contains("isessionTicket(N1 . CI)")
                || !ticketRequests.contains("isessionTicket(N2 . SI)")) {
            throw new AssertionError("missing independent client and server ticket requests: " + ticketRequests);
        }
        if (new TlsConfigurationRenderer().render(profiles("TLS13", "reconnectFull: true\n"))
                .contains("ireconnectFull")) throw new AssertionError("unsupported model token");
        if (new TlsConfigurationRenderer().render(profiles("TLS12", "renegotiation: true\n"))
                .contains("irenegotiation")) throw new AssertionError("unsupported model token");
        String featureConfiguration = new TlsConfigurationRenderer().render(profiles("TLS13", """
                EarlyData: true
                sendEarlyDataAt: 2
                PostHandshakeAuth: true
                ApplicationDataReq: true
                """, """
                EarlyData: true
                PostHandshakeAuth: true
                ApplicationDataReq: true
                """));
        for (String expected : List.of(
                "iearlyData(N1 . CI)", "iearlyData(N2 . SI)",
                "iSendEarlyDataAt(N1 . CI, 2)",
                "ipostHandshakeAuth(N1 . CI)", "ipostHandshakeAuth(N2 . SI)")) {
            if (!featureConfiguration.contains(expected)) throw new AssertionError(featureConfiguration);
        }
        if (featureConfiguration.contains("iapplicationDataReq")) {
            throw new AssertionError("obsolete application-data request emitted: " + featureConfiguration);
        }
        String disabledEarlyData = new TlsConfigurationRenderer().render(
                profiles("TLS13", "sendEarlyDataAt: 0\n"));
        if (!disabledEarlyData.contains("iSendEarlyDataAt(N1 . CI, 0)")) {
            throw new AssertionError(disabledEarlyData);
        }
        String legacyDisabledEarlyData = new TlsConfigurationRenderer().render(
                profiles("TLS13", "earlyDataHandshake: 0\n"));
        if (!legacyDisabledEarlyData.contains("iSendEarlyDataAt(N1 . CI, 0)")) {
            throw new AssertionError(legacyDisabledEarlyData);
        }
        String disabledPostHandshakeTraffic = new TlsConfigurationRenderer().render(profiles("TLS13", """
                postHandshakeCount: 0
                applicationDataCount: 0
                """, """
                postHandshakeCount: 0
                applicationDataCount: 0
                """));
        for (String expected : List.of(
                "iNthPostHandshakeAuth(N1 . CI, 0)", "iNthPostHandshakeAuth(N2 . SI, 0)",
                "iNthApplicationData(N1 . CI, 0)", "iNthApplicationData(N2 . SI, 0)")) {
            if (!disabledPostHandshakeTraffic.contains(expected)) {
                throw new AssertionError(disabledPostHandshakeTraffic);
            }
        }
        String legacyConfiguration = new TlsConfigurationRenderer().render(profiles("TLS13", """
                EarlyDataReq: true
                earlyDataHandshake: 2
                PostClientAuthWait: true
                """, """
                EarlyDataWait: true
                PostClientAuthReq: true
                """));
        for (String expected : List.of(
                "iearlyData(N1 . CI)", "iearlyData(N2 . SI)",
                "iSendEarlyDataAt(N1 . CI, 2)",
                "ipostHandshakeAuth(N1 . CI)", "ipostHandshakeAuth(N2 . SI)")) {
            if (!legacyConfiguration.contains(expected)) throw new AssertionError(legacyConfiguration);
        }
        for (String invalid : List.of("resumption2: true\n", "renegotiation: true\n")) {
            try {
                new TlsConfigurationRenderer().render(profiles("TLS13", invalid));
                throw new AssertionError("TLS 1.2 request accepted for TLS 1.3 only profile: " + invalid);
            } catch (IllegalArgumentException expected) {
                if (!expected.getMessage().contains("requires the client to offer TLS-12")) throw expected;
            }
        }
        try {
            new TlsConfigurationRenderer().render(profiles("TLS12", "resumption3: true\n"));
            throw new AssertionError("TLS 1.3 resumption accepted for TLS 1.2 only profile");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains("requires the client to offer TLS-13")) throw expected;
        }
        try {
            profiles("TLS13", "Reconnect: true\n");
            throw new AssertionError("legacy Reconnect must be rejected");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains("use target.resume")) throw expected;
        }
        try {
            profiles("TLS12", "Renegotiation: true\n");
            throw new AssertionError("legacy Renegotiation must be rejected");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains("use renegotiation")) throw expected;
        }
        try {
            profiles("TLS12", "NewSessionTicketWait: true\n");
            throw new AssertionError("legacy NewSessionTicketWait must be rejected");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains("use SessionTicket")) throw expected;
        }
        var hex = new UserTerm.Call("bytes", List.of(new UserTerm.Atom("0x0102")));
        if (!Arrays.equals(new byte[] {1, 2}, ByteValueSyntax.parse(hex).bytes())) {
            throw new AssertionError("legacy hexadecimal payload changed");
        }
    }
}
