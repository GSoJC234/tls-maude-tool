package mta.user.profile;

import mta.user.common.UserTerm;
import mta.user.common.ByteValueSyntax;
import mta.user.profile.antlr.TLSProfileBaseVisitor;
import mta.user.profile.antlr.TLSProfileParser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class TLSProfileBuildingVisitor extends TLSProfileBaseVisitor<Object> {

    private static final Set<String> TARGET_ONLY_FIELDS = Set.of(
            "LibraryName",
            "LibraryVersion",
            "LibraryPath",
            "DockerfilePath");
    private static final Set<String> REQUIRED_CERTIFICATE_FIELDS = Set.of(
            "CACertificateType",
            "CertificateType",
            "PrivateKeyType",
            "CertificateSignatureAlgorithm");

    @Override
    public Object visitProfiles(TLSProfileParser.ProfilesContext ctx) {
        TLSProfiles profiles = new TLSProfiles();
        for (TLSProfileParser.ProfileBlockContext profileBlockContext : ctx.profileBlock()) {
            ProfileEntry entry = (ProfileEntry) visit(profileBlockContext);
            profiles.putProfile(entry.name(), entry.profile());
        }
        return profiles;
    }

    @Override
    public Object visitProfileBlock(TLSProfileParser.ProfileBlockContext ctx) {
        String profileName = readProfileName(ctx.profileName());
        TLSProfile profile = new TLSProfile();
        if (TLSProfiles.TESTER.equals(profileName)) {
            profile.setTestRole(TestRole.Tester);
        } else if (TLSProfiles.TARGET.equals(profileName)) {
            profile.setTestRole(TestRole.Target);
        }

        for (TLSProfileParser.ProfileEntryContext entryContext : ctx.profileEntry()) {
            applyProfileEntry(profile, entryContext);
        }
        validateProfileBlock(profileName, profile);
        return new ProfileEntry(profileName, profile);
    }

    private void applyProfileEntry(TLSProfile profile, TLSProfileParser.ProfileEntryContext ctx) {
        String fieldName = readIdentifier(ctx.identifier());
        @SuppressWarnings("unchecked")
        List<UserTerm> values = (List<UserTerm>) visit(ctx.profileValue());
        if (values.stream().anyMatch(ByteValueSyntax::containsInvalidByteValue)) {
            throw new IllegalArgumentException("TLSProfile " + fieldName
                    + " supports byte(...) but not invalidByte(...)");
        }
        if ("DockerfilePath".equals(fieldName)
                && (values.size() != 1
                    || !(values.get(0) instanceof UserTerm.StringLiteral path)
                    || path.value().isBlank())) {
            throw new IllegalArgumentException("TLSProfiles DockerfilePath expects one nonempty quoted path");
        }
        TLSProfileValueNormalizer.validate(fieldName, values);
        profile.putRawField(fieldName, values);

        String scalar = values.isEmpty() ? "" : values.get(0).source();
        // SupportedGroups may include OpenSSL's runtime-only DEFAULT keyword. The
        // field has no scalar profile member, and formal rendering rejects it.
        List<UserTerm> normalizedValues = "SupportedGroups".equals(fieldName)
                ? values
                : TLSProfileValueNormalizer.toMaudeTerms(fieldName, values);
        String normalizedScalar = normalizedValues.isEmpty() ? "" : normalizedValues.get(0).source();
        boolean opaqueBytes = values.stream().anyMatch(ByteValueSyntax::containsByteValue);
        switch (fieldName) {
            case "TestRole" -> { if (!opaqueBytes) profile.setTestRole(TestRole.fromValue(scalar)); }
            case "TLSRole" -> { if (!opaqueBytes) profile.setTlsRole(TLSRole.fromValue(scalar)); }
            case "LibraryName" -> profile.setLibraryName(stripQuotes(scalar));
            case "LibraryVersion" -> profile.setLibraryVersion(stripQuotes(scalar));
            case "LibraryPath" -> profile.setLibraryPath(stripQuotes(scalar));
            case "CACertificateType" -> profile.setCaCertificateType(normalizedScalar);
            case "CertificateType" -> profile.setCertificateType(normalizedScalar);
            case "PrivateKeyType" -> profile.setPrivateKeyType(normalizedScalar);
            case "CertificateSignatureAlgorithm" ->
                    profile.setCertificateSignatureAlgorithm(firstNormalized(fieldName, normalizedValues));
            case "CACertificateSignatureAlgorithm" ->
                    profile.setCaCertificateSignatureAlgorithm(firstNormalized(fieldName, normalizedValues));
            case "CACertificatePath" -> profile.setCaCertificatePath(stripQuotes(scalar));
            case "CertificatePath" -> profile.setCertificatePath(stripQuotes(scalar));
            case "PrivateKeyPath" -> profile.setPrivateKeyPath(stripQuotes(scalar));
            case "Ip" -> profile.setIp(stripQuotes(scalar));
            case "Port" -> { if (!opaqueBytes) profile.setPort(parsePort(fieldName, values)); }
            case "ConnectionIp" -> profile.setConnectionIp(stripQuotes(scalar));
            case "ConnectionPort" -> { if (!opaqueBytes) profile.setConnectionPort(parsePort(fieldName, values)); }
            default -> {
            }
        }
    }

    private static void validateProfileBlock(String profileName, TLSProfile profile) {
        Map<String, List<UserTerm>> rawFields = profile.getRawFields();
        TestRole role = profile.getTestRole();
        if (TLSProfileValueNormalizer.hasOpenSslDefaultGroup(rawFields.get("SupportedGroups"))
                && (role != TestRole.Target || !"openSSL".equals(profile.getLibraryName()))) {
            throw new IllegalArgumentException("TLSProfiles " + profileName
                    + " SupportedGroups openssl-default requires TestRole: Target and LibraryName: openSSL");
        }
        if (role == null) {
            throw new IllegalArgumentException("TLSProfiles " + profileName + " must define TestRole");
        }
        if (TLSProfiles.TESTER.equals(profileName) && role != TestRole.Tester) {
            throw new IllegalArgumentException("TLSProfiles tester block must have TestRole: Tester");
        }
        if (TLSProfiles.TARGET.equals(profileName) && role != TestRole.Target) {
            throw new IllegalArgumentException("TLSProfiles target block must have TestRole: Target");
        }
        if (TLSProfiles.TESTER.equals(profileName)) {
            for (String fieldName : TARGET_ONLY_FIELDS) {
                if (rawFields.containsKey(fieldName)) {
                    throw new IllegalArgumentException("TLSProfiles tester profile must not define "
                            + fieldName + "; target metadata belongs to target");
                }
            }
        }
        if (role == TestRole.Target && !rawFields.containsKey("LibraryPath")) {
            throw new IllegalArgumentException("TLSProfiles " + profileName + " target profile must define LibraryPath");
        }
        if (role == TestRole.MITM) {
            for (String fieldName : Set.of("Ip", "Port", "ConnectionIp", "ConnectionPort",
                    "CertificatePath", "PrivateKeyPath")) {
                if (!rawFields.containsKey(fieldName)) {
                    throw new IllegalArgumentException("TLSProfiles " + profileName
                            + " MITM profile must define " + fieldName);
                }
            }
            if (profile.getIp().isBlank() || profile.getConnectionIp().isBlank()
                    || profile.getCertificatePath().isBlank()
                    || profile.getPrivateKeyPath().isBlank()) {
                throw new IllegalArgumentException("TLSProfiles " + profileName
                        + " MITM endpoints and credentials must not be empty");
            }
            return;
        }
        for (String fieldName : REQUIRED_CERTIFICATE_FIELDS) {
            if (!rawFields.containsKey(fieldName)) {
                throw new IllegalArgumentException("TLSProfiles " + profileName
                        + " profile must define " + fieldName);
            }
        }
        if (profile.getCertificateType() != null
                && profile.getPrivateKeyType() != null
                && !rawFields.getOrDefault("CertificateType", List.of()).stream().anyMatch(ByteValueSyntax::containsByteValue)
                && !rawFields.getOrDefault("PrivateKeyType", List.of()).stream().anyMatch(ByteValueSyntax::containsByteValue)
                && !profile.getCertificateType().equals(profile.getPrivateKeyType())) {
            throw new IllegalArgumentException("TLSProfiles " + profileName
                    + " profile CertificateType must match PrivateKeyType");
        }
    }

    @Override
    public Object visitProfileValue(TLSProfileParser.ProfileValueContext ctx) {
        if (ctx.listTerm() != null) {
            UserTerm.ListTerm list = (UserTerm.ListTerm) visit(ctx.listTerm());
            return new ArrayList<UserTerm>(list.values());
        }
        List<UserTerm> values = new ArrayList<UserTerm>();
        values.add((UserTerm) visit(ctx.term()));
        return values;
    }

    @Override
    public Object visitTerm(TLSProfileParser.TermContext ctx) {
        return visit(ctx.dottedTerm());
    }

    @Override
    public Object visitDottedTerm(TLSProfileParser.DottedTermContext ctx) {
        List<TLSProfileParser.PrimaryTermContext> parts = ctx.primaryTerm();
        if (parts.size() == 1) {
            return visit(parts.get(0));
        }

        List<UserTerm> renderedParts = new ArrayList<UserTerm>();
        for (TLSProfileParser.PrimaryTermContext part : parts) {
            renderedParts.add((UserTerm) visit(part));
        }
        return new UserTerm.Dotted(renderedParts);
    }

    @Override
    public Object visitPrimaryTerm(TLSProfileParser.PrimaryTermContext ctx) {
        if (ctx.functionTerm() != null) {
            return visit(ctx.functionTerm());
        }
        if (ctx.rawMaudeCall() != null) {
            return new UserTerm.RawMaude((String) visit(ctx.rawMaudeCall()));
        }
        if (ctx.indexedTerm() != null) {
            return visit(ctx.indexedTerm());
        }
        if (ctx.listTerm() != null) {
            return visit(ctx.listTerm());
        }
        if (ctx.braceTerm() != null) {
            return visit(ctx.braceTerm());
        }
        if (ctx.stringLiteral() != null) {
            return new UserTerm.StringLiteral(stripQuotes(ctx.stringLiteral().STRING().getText()));
        }
        if (ctx.identifier() != null) {
            return new UserTerm.Atom(readIdentifier(ctx.identifier()));
        }
        if (ctx.numberLiteral() != null) {
            return new UserTerm.Atom(ctx.numberLiteral().NUMBER().getText());
        }
        return visit(ctx.term());
    }

    @Override
    public Object visitRawMaudeCall(TLSProfileParser.RawMaudeCallContext ctx) {
        return stripQuotes(ctx.stringLiteral().STRING().getText());
    }

    @Override
    public Object visitFunctionTerm(TLSProfileParser.FunctionTermContext ctx) {
        return new UserTerm.Call(readIdentifier(ctx.identifier()), readTermList(ctx.termList()));
    }

    @Override
    public Object visitIndexedTerm(TLSProfileParser.IndexedTermContext ctx) {
        return new UserTerm.Indexed(readIdentifier(ctx.identifier()), (UserTerm) visit(ctx.term()));
    }

    @Override
    public Object visitListTerm(TLSProfileParser.ListTermContext ctx) {
        return new UserTerm.ListTerm(readTermList(ctx.termList()));
    }

    @Override
    public Object visitBraceTerm(TLSProfileParser.BraceTermContext ctx) {
        return new UserTerm.BraceTerm(readTermList(ctx.termList()));
    }

    private List<UserTerm> readTermList(TLSProfileParser.TermListContext ctx) {
        List<UserTerm> terms = new ArrayList<UserTerm>();
        if (ctx == null) {
            return terms;
        }
        for (TLSProfileParser.TermContext termContext : ctx.term()) {
            terms.add((UserTerm) visit(termContext));
        }
        return terms;
    }

    private static String readProfileName(TLSProfileParser.ProfileNameContext ctx) {
        if (ctx.TESTER() != null) {
            return TLSProfiles.TESTER;
        }
        if (ctx.TARGET() != null) {
            return TLSProfiles.TARGET;
        }
        return readIdentifier(ctx.identifier());
    }

    private static int parsePort(String fieldName, List<UserTerm> values) {
        if (values.size() != 1 || !(values.get(0) instanceof UserTerm.Atom atom)) {
            throw new IllegalArgumentException("TLSProfiles field " + fieldName
                    + " expects one numeric TCP port");
        }
        try {
            int port = Integer.parseInt(atom.text());
            if (port > 0 && port <= 65535) {
                return port;
            }
        } catch (NumberFormatException ignored) {
            // Report the same validation error for non-numeric and out-of-range ports.
        }
        throw new IllegalArgumentException("TLSProfiles field " + fieldName
                + " expects a TCP port from 1 to 65535");
    }

    private static String readIdentifier(TLSProfileParser.IdentifierContext ctx) {
        return ctx.IDENTIFIER().getText();
    }

    private static String stripQuotes(String text) {
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            return text.substring(1, text.length() - 1);
        }
        return text;
    }

    private static UserTerm firstNormalized(String fieldName, List<UserTerm> values) {
        if (values == null || values.size() != 1) {
            throw new IllegalArgumentException("TLSProfiles field " + fieldName
                    + " expects exactly one normalized value");
        }
        return values.get(0);
    }

    private record ProfileEntry(String name, TLSProfile profile) {
    }
}
