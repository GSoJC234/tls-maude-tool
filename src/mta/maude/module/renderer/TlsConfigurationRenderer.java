package mta.maude.module.renderer;

import mta.user.common.UserTerm;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileValueNormalizer;
import mta.user.profile.TLSProfiles;
import mta.user.profile.TLSRole;
import mta.user.profile.TestRole;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

public class TlsConfigurationRenderer {
    private static final String CLIENT_TID = "N1 . CI";
    private static final String SERVER_TID = "N2 . SI";
    private static final Set<String> SPLIT_HANDSHAKE_TYPES = Set.of(
            "client-hello", "server-hello", "certificate", "server-key-exchange",
            "certificate-request", "server-hello-done", "client-key-exchange",
            "certificate-verify", "finished", "encrypted-extension",
            "hello-retry-request", "end-of-early-data", "new-session-ticket");
    // OpenSSL 3.5.5 DEFAULT, in preference order, restricted to groups modeled by TLS-Maude.
    // The target profile itself still carries DEFAULT for the real OpenSSL process.
    private static final List<String> OPENSSL_3_5_5_DEFAULT_MODEL_GROUPS = List.of(
            "x25519", "secp256r1", "secp384r1", "secp521r1", "ffdhe2048", "ffdhe3072");

    private static final Set<String> SERVER_OWNED_FIELDS = Set.of(
            "ClientCertificateTypes",
            "ClientCertificateAlgos",
            "CertificateRequest",
            "EarlyDataWait",
            "PostClientAuthReq",
            "PostClientAuthRequest"
    );

    private static final Set<String> CLIENT_OWNED_FIELDS = Set.of(
            "renegotiation",
            "EarlyDataReq",
            "EarlyDataRequest",
            "earlyDataHandshake",
            "sendEarlyDataAt",
            "PostClientAuthWait"
    );

    public String renderEq(String opName, TLSProfiles profiles) {
        return "  op "
                + opName
                + " : -> TLSConfiguration ."
                + System.lineSeparator()
                + "  eq "
                + opName
                + " = "
                + render(profiles)
                + " .";
    }

    public String render(TLSProfiles profiles) {
        validateProfiles(profiles);
        validateRequestVersions(profiles);

        List<String> items = new ArrayList<String>();
        int testerMarkers = 0;
        int targetMarkers = 0;
        for (Map.Entry<String, TLSProfile> entry : profiles.getProfiles().entrySet()) {
            String profileName = entry.getKey();
            TLSProfile profile = entry.getValue();
            String tid = profileTId(profile);
            TestRole testRole = effectiveTestRole(profileName, profile);
            if (testRole == TestRole.Tester) {
                items.add("tester(" + tid + ")");
                testerMarkers++;
            } else if (testRole == TestRole.Target) {
                items.add("target(" + tid + ")");
                targetMarkers++;
            }
            addProfileItems(items, profileName, profile, tid, profiles);
        }
        if (testerMarkers != 1 || targetMarkers != 1) {
            throw new IllegalArgumentException("TLSProfiles must define exactly one Tester and one Target profile");
        }

        if (items.isEmpty()) {
            return "none";
        }

        StringJoiner joiner = new StringJoiner(System.lineSeparator() + "     ");
        for (String item : items) {
            joiner.add(item);
        }
        return joiner.toString();
    }

    private void validateProfiles(TLSProfiles profiles) {
        if (profiles.getTester() == null) {
            throw new IllegalArgumentException("TLSProfiles must define tester profile");
        }
        if (profiles.getTarget() == null) {
            throw new IllegalArgumentException("TLSProfiles must define target profile");
        }
        for (Map.Entry<String, TLSProfile> entry : profiles.getProfiles().entrySet()) {
            List<UserTerm> resume = entry.getValue().getRawFields().get("resume");
            if (resume == null) {
                continue;
            }
            if (effectiveTestRole(entry.getKey(), entry.getValue()) != TestRole.Target) {
                throw new IllegalArgumentException("TLSProfiles resume is only valid for Target profiles");
            }
            TLSProfileValueNormalizer.toMaudeTerms("resume", resume);
        }
    }

    private void validateRequestVersions(TLSProfiles profiles) {
        TLSProfile client = profiles.getProfiles().values().stream()
                .filter(p -> p.getTlsRole() == TLSRole.Client).findFirst().orElse(null);
        if (client == null) {
            return;
        }
        String versionField = client.getRawFields().containsKey("SupportedVersions")
                ? "SupportedVersions" : "Version";
        List<UserTerm> versions = TLSProfileValueNormalizer.toMaudeTerms(versionField,
                client.getRawFields().get(versionField));
        for (TLSProfile profile : profiles.getProfiles().values()) {
            for (String field : List.of("renegotiation", "resumption2", "resumption3")) {
                List<UserTerm> values = profile.getRawFields().get(field);
                if (values == null || !isEnabled(values)) {
                    continue;
                }
                String required = switch (field) {
                    case "renegotiation", "resumption2" -> "TLS-12";
                    default -> "TLS-13";
                };
                if (versions.stream().noneMatch(v -> required.equals(v.source()))) {
                    throw new IllegalArgumentException(field + " requires the client to offer " + required
                            + " in the current model");
                }
            }
        }
    }

    private void addProfileItems(List<String> items,
                                 String profileName,
                                 TLSProfile profile,
                                 String tid,
                                 TLSProfiles profiles) {
        addCertificateAndKeyItems(items, profile, tid, profileName, profiles);
        for (Map.Entry<String, List<UserTerm>> field : profile.getRawFields().entrySet()) {
            if ("splitHandshake".equals(field.getKey())) {
                items.add(renderSplitHandshake(tid, field.getValue()));
                continue;
            }
            String constructor = tlsConfigurationConstructor(field.getKey());
            if (constructor == null) {
                continue;
            }
            String fieldTid = fieldTId(field.getKey(), tid);
            if (isFlagField(field.getKey())) {
                if (isEnabled(field.getValue())) {
                    items.add(constructor + "(" + fieldTid + ")");
                }
                continue;
            }
            if ("KeyUpdateReq".equals(field.getKey()) || "KeyUpdateRequest".equals(field.getKey())) {
                if (isEnabled(field.getValue())) {
                    List<UserTerm> keyUpdateType = profile.getRawFields().get("KeyUpdateReqType");
                    if (keyUpdateType == null) {
                        keyUpdateType = profile.getRawFields().get("KeyUpdateRequestType");
                    }
                    if (keyUpdateType != null && !keyUpdateType.isEmpty()) {
                        items.add("ikeyUpdateReq(" + fieldTid + ", "
                                + renderValues("KeyUpdateReqType", keyUpdateType, profileName, profiles)
                                + ")");
                    } else {
                        items.add("ikeyUpdateReq(" + fieldTid + ")");
                    }
                }
                continue;
            }
            items.add(constructor
                    + "("
                    + fieldTid
                    + ", "
                    + renderValues(field.getKey(), field.getValue(), profileName, profiles)
                    + ")");
        }
    }

    private String renderSplitHandshake(String tid, List<UserTerm> values) {
        if (values == null || values.size() != 1
                || !(values.get(0) instanceof UserTerm.Call call)
                || !SPLIT_HANDSHAKE_TYPES.contains(call.name())
                || call.arguments().size() != 1
                || !(call.arguments().get(0) instanceof UserTerm.Atom offset)
                || !offset.text().matches("[0-9]+")) {
            throw new IllegalArgumentException("splitHandshake expects a handshake-type(nonnegative-offset)");
        }
        int count;
        try {
            count = Integer.parseInt(offset.text());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("splitHandshake offset exceeds the supported integer range", ex);
        }
        return "isplitHandshake(" + tid + ", " + call.name() + ", " + count + ")";
    }

    private void addCertificateAndKeyItems(List<String> items,
                                           TLSProfile profile,
                                           String tid,
                                           String profileName,
                                           TLSProfiles profiles) {
        requireCertificateField(profile.getCaCertificateType(), "CACertificateType", profileName);
        requireCertificateField(profile.getCertificateType(), "CertificateType", profileName);
        requireCertificateField(profile.getPrivateKeyType(), "PrivateKeyType", profileName);
        requireCertificateField(profile.getCertificateSignatureAlgorithm(),
                "CertificateSignatureAlgorithm", profileName);

        List<UserTerm> chainSignatures = profile.getRawFields().get("CertificateChainSignatureAlgorithms");
        if (chainSignatures == null) {
            chainSignatures = List.of(profile.getCertificateSignatureAlgorithm());
        } else {
            chainSignatures = TLSProfileValueNormalizer.toMaudeTerms(
                    "CertificateChainSignatureAlgorithms", chainSignatures);
            if (chainSignatures.isEmpty()) {
                throw new IllegalArgumentException("TLSProfiles " + profileName
                        + " CertificateChainSignatureAlgorithms must contain a leaf algorithm");
            }
        }
        // The configured certificate list keeps the wire order: leaf first,
        // followed by intermediates. The existing model checks every list
        // element for disallowed MD5/SHA-1 signatures.
        StringJoiner certificateList = new StringJoiner(" ");
        for (int index = 0; index < chainSignatures.size(); index++) {
            String publicKeyType = index == 0
                    ? profile.getCertificateType() : profile.getCaCertificateType();
            certificateList.add("makeCertificate(" + tid + ", " + publicKeyType
                    + ", " + renderTerm(chainSignatures.get(index), profileName, profiles)
                    + ", " + profile.getCaCertificateType() + ")");
        }
        items.add("icertificates(" + tid + ", " + certificateList + ")");
        items.add("ipublicKeys(" + tid + ", makePubKey(CA, " + profile.getCaCertificateType() + "))");
        items.add("iprivateKeys(" + tid + ", makePrvKey(" + tid + ", " + profile.getPrivateKeyType() + "))");
    }

    private void requireCertificateField(Object value, String fieldName, String profileName) {
        if (value == null) {
            throw new IllegalArgumentException("TLSProfiles " + profileName
                    + " profile must define " + fieldName);
        }
    }

    private String tlsConfigurationConstructor(String fieldName) {
        return switch (fieldName) {
            case "Version" -> "iversion";
            case "CipherSuites" -> "icipherSuites";
            case "Compressions" -> "icompressions";
            case "ECPointFormats" -> "iec-point-formats";
            case "ClientCertificateTypes" -> "icertificateTypes";
            case "ClientCertificateAlgos" -> "icertificateAlgos";
            case "SupportedVersions" -> "isupported-versions";
            case "SignatureAlgorithms" -> "isignature-algorithms";
            case "SignatureAlgorithmsCert" -> "isignature-algorithms-cert";
            case "SupportedGroups" -> "isupported-groups";
            case "PSKKeyExchangeModes", "PskKeyExchangeModes" -> "ipsk-key-exchange-modes";
            case "KeyShares" -> "ikey-shares";
            case "CertificateRequest" -> "icertificateRequest";
            // These are connection actions, not TLS-INITIALIZATION constructors.
            // Emitting an iresumption2 token makes the generated Maude module invalid.
            case "SecureRenegotiation" -> "isecureRenegotiation";
            case "Heartbeat" -> "iheartbeat";
            case "SessionTicket" -> "isessionTicket";
            case "newSessionTicketCount" -> "iNthNewSessionTicket";
            case "keyUpdateCount" -> "iNthKeyUpdate";
            case "postHandshakeCount" -> "iNthPostHandshakeAuth";
            case "applicationDataCount" -> "iNthApplicationData";
            case "ApplicationDataPayload" -> "iapplicationDataPayload";
            case "EarlyData", "earlyData", "EarlyDataReq", "EarlyDataRequest", "EarlyDataWait" -> "iearlyData";
            case "earlyDataHandshake", "sendEarlyDataAt" -> "iSendEarlyDataAt";
            case "PostHandshakeAuth", "postHandshakeAuth", "PostClientAuthReq", "PostClientAuthRequest", "PostClientAuthWait" -> "ipostHandshakeAuth";
            case "KeyUpdateReq", "KeyUpdateRequest" -> "ikeyUpdateReq";
            case "KeyUpdateWait" -> "ikeyUpdateWait";
            case "CKS", "Cks" -> "icks";
            default -> null;
        };
    }

    private boolean isFlagField(String fieldName) {
        return switch (fieldName) {
            case "CertificateRequest",
                    "renegotiation",
                    "resumption2",
                    "resumption3",
                    "reconnectFull",
                    "SecureRenegotiation",
                    "Heartbeat",
                    "SessionTicket",
                    "earlyData",
                    "EarlyDataReq",
                    "EarlyDataRequest",
                    "EarlyData",
                    "EarlyDataWait",
                    "PostHandshakeAuth",
                    "postHandshakeAuth",
                    "PostClientAuthReq",
                    "PostClientAuthRequest",
                    "PostClientAuthWait",
                    "KeyUpdateWait",
                    "CKS",
                    "Cks" -> true;
            default -> false;
        };
    }

    private boolean isEnabled(List<UserTerm> values) {
        if (values == null || values.isEmpty()) {
            return true;
        }
        String value = values.get(0).source().toLowerCase(Locale.ROOT);
        return "true".equals(value);
    }

    private String renderValues(String fieldName, List<UserTerm> values, String profileName, TLSProfiles profiles) {
        if (values == null || values.isEmpty()) {
            return "nil";
        }
        if ("SupportedGroups".equals(fieldName)
                && TLSProfileValueNormalizer.hasOpenSslDefaultGroup(values)) {
            values = expandOpenSslDefaultGroups(values, profiles.getProfile(profileName));
        }
        values = TLSProfileValueNormalizer.toMaudeTerms(fieldName, values);
        StringJoiner joiner = new StringJoiner(" ");
        for (UserTerm value : values) {
            joiner.add(renderTerm(value, profileName, profiles));
        }
        return joiner.toString();
    }

    private List<UserTerm> expandOpenSslDefaultGroups(List<UserTerm> values, TLSProfile profile) {
        if (!"openSSL".equals(profile.getLibraryName())
                || !"3.5.5".equals(profile.getLibraryVersion())) {
            throw new IllegalArgumentException("TLSProfiles SupportedGroups openssl-default has no "
                    + "model group expansion for this OpenSSL version: " + profile.getLibraryVersion());
        }
        LinkedHashSet<UserTerm> expanded = new LinkedHashSet<>();
        for (UserTerm value : values) {
            if (TLSProfileValueNormalizer.isOpenSslDefaultGroup(value)) {
                for (String group : OPENSSL_3_5_5_DEFAULT_MODEL_GROUPS) {
                    expanded.add(new UserTerm.Atom(group));
                }
            } else {
                expanded.add(value);
            }
        }
        return List.copyOf(expanded);
    }

    private String renderTerm(UserTerm term, String profileName, TLSProfiles profiles) {
        if (term instanceof UserTerm.Atom atom) {
            return switch (atom.text()) {
                case "self" -> profileTId(profiles.getProfile(profileName));
                case "tester" -> profileTId(profileByTestRole(profiles, TestRole.Tester));
                case "target" -> profileTId(profileByTestRole(profiles, TestRole.Target));
                case "client" -> CLIENT_TID;
                case "server" -> SERVER_TID;
                default -> atom.text();
            };
        }
        if (term instanceof UserTerm.StringLiteral literal) {
            return literal.source();
        }
        if (term instanceof UserTerm.RawMaude rawMaude) {
            return rawMaude.text();
        }
        if (term instanceof UserTerm.Call call) {
            StringJoiner joiner = new StringJoiner(", ");
            for (UserTerm argument : call.arguments()) {
                joiner.add(renderTerm(argument, profileName, profiles));
            }
            return call.name() + "(" + joiner + ")";
        }
        if (term instanceof UserTerm.ListTerm list) {
            StringJoiner joiner = new StringJoiner(" ");
            for (UserTerm value : list.values()) {
                joiner.add(renderTerm(value, profileName, profiles));
            }
            return joiner.toString();
        }
        if (term instanceof UserTerm.BraceTerm brace) {
            StringJoiner joiner = new StringJoiner(", ", "{", "}");
            for (UserTerm value : brace.values()) {
                joiner.add(renderTerm(value, profileName, profiles));
            }
            return joiner.toString();
        }
        if (term instanceof UserTerm.Indexed indexed) {
            return indexed.name() + "[" + renderTerm(indexed.index(), profileName, profiles) + "]";
        }
        if (term instanceof UserTerm.Dotted dotted) {
            StringJoiner joiner = new StringJoiner(" . ");
            for (UserTerm part : dotted.parts()) {
                joiner.add(renderTerm(part, profileName, profiles));
            }
            return joiner.toString();
        }
        if (term instanceof UserTerm.Parameter parameter) {
            throw new IllegalArgumentException("Parameters are not supported in TLSProfiles: "
                    + parameter.source());
        }
        throw new IllegalArgumentException("Unsupported TLS profile term: " + term);
    }

    private TestRole effectiveTestRole(String profileName, TLSProfile profile) {
        if (profile.getTestRole() != null) {
            return profile.getTestRole();
        }
        if (TLSProfiles.TESTER.equals(profileName)) {
            return TestRole.Tester;
        }
        if (TLSProfiles.TARGET.equals(profileName)) {
            return TestRole.Target;
        }
        return null;
    }

    private TLSProfile profileByTestRole(TLSProfiles profiles, TestRole testRole) {
        TLSProfile matched = null;
        for (Map.Entry<String, TLSProfile> entry : profiles.getProfiles().entrySet()) {
            if (effectiveTestRole(entry.getKey(), entry.getValue()) != testRole) {
                continue;
            }
            if (matched != null) {
                throw new IllegalArgumentException("TLSProfiles must define exactly one " + testRole + " profile");
            }
            matched = entry.getValue();
        }
        if (matched == null) {
            throw new IllegalArgumentException("TLSProfiles must define a " + testRole + " profile");
        }
        return matched;
    }

    private String fieldTId(String fieldName, String defaultTid) {
        if (SERVER_OWNED_FIELDS.contains(fieldName)) {
            return SERVER_TID;
        }
        if (CLIENT_OWNED_FIELDS.contains(fieldName)) {
            return CLIENT_TID;
        }
        return defaultTid;
    }

    private String profileTId(TLSProfile profile) {
        if (profile == null) {
            throw new IllegalArgumentException("Unknown TLS profile");
        }
        TLSRole tlsRole = profile.getTlsRole();
        if (tlsRole == null) {
            throw new IllegalArgumentException("TLSProfile must define TLSRole");
        }
        return switch (tlsRole) {
            case Client -> CLIENT_TID;
            case Server -> SERVER_TID;
            case Mitm -> throw new IllegalArgumentException(
                    "TLSRole Mitm is not supported by the generated initial TLS system");
        };
    }
}
