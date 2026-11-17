package mta.user.common;

import mta.maude.module.GeneratedTestModuleSpec;
import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorModificationSpec;
import mta.user.behavior.BehaviorSpec;
import mta.user.behavior.BehaviorSpecExpander;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileLoader;
import mta.user.valuedomain.ValueDomainsLoader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import java.util.regex.Pattern;

/**
 * Replaces every value-position byte literal with an opaque, generation-local reference.
 * There is deliberately no field allowlist: a value can be introduced by either DSL.
 */
public final class ByteReferenceRegistry {

    private static final Pattern RAW_BYTE_CALL = Pattern.compile(
            "(?<![A-Za-z0-9_-])(?:byte|bytes|invalidByte)\\s*\\(");
    private static final Pattern REFERENCE = Pattern.compile(
            "(?<![A-Za-z0-9_-])(invalidByteRef|byteRef)\\s*\\(\\s*([0-9]+)\\s*\\)");
    private static final Pattern REFERENCE_START = Pattern.compile(
            "(?<![A-Za-z0-9_-])(?:invalidByteRef|byteRef)\\s*\\(");

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public static ByteReferenceRegistry lower(GeneratedTestModuleSpec spec) {
        return lower(spec, null);
    }

    public static ByteReferenceRegistry lower(GeneratedTestModuleSpec spec, Path profilePath) {
        ByteReferenceRegistry registry = new ByteReferenceRegistry();
        registry.lowerProfiles(spec, profilePath);
        registry.lowerBehavior(spec);
        return registry;
    }

    /** Rebuild the same occurrence-order bindings directly from the current DSL inputs. */
    public static ByteReferenceRegistry fromSources(Path profilePath, Path behaviorPath,
                                                     Path valueDomainPath) {
        if (profilePath == null) {
            throw new IllegalArgumentException("Byte references require a TLSProfile path");
        }
        GeneratedTestModuleSpec spec = new GeneratedTestModuleSpec();
        spec.setTlsProfiles(new TLSProfileLoader().loadTLSProfiles(profilePath));
        spec.setBehaviorDeviationSpecification(behaviorPath == null
                ? new BehaviorDeviationSpecification()
                : new BehaviorSpecLoader().loadBehaviorDeviationSpecification(behaviorPath));
        if (valueDomainPath != null) {
            spec.setValueDomainsSpec(new ValueDomainsLoader().load(valueDomainPath));
        }
        return lower(spec, profilePath);
    }

    /** Resolve only referenced IDs and constructor kinds; no sidecar or source hash is required. */
    public static ByteReferenceRegistry forScenario(String scenario, Path profilePath,
                                                    Path behaviorPath, Path valueDomainPath) {
        if (scenario == null || !REFERENCE_START.matcher(scenario).find()) {
            return null;
        }
        ByteReferenceRegistry registry = fromSources(profilePath, behaviorPath, valueDomainPath);
        var starts = REFERENCE_START.matcher(scenario);
        var complete = REFERENCE.matcher(scenario);
        int startCount = 0;
        while (starts.find()) {
            startCount++;
        }
        int completeCount = 0;
        while (complete.find()) {
            completeCount++;
            registry.resolve(complete.group(2), "invalidByteRef".equals(complete.group(1)));
        }
        if (startCount != completeCount) {
            throw new IllegalArgumentException("Malformed byteRef/invalidByteRef in scen");
        }
        return registry;
    }

    public Map<String, Entry> entries() {
        return Collections.unmodifiableMap(entries);
    }

    public byte[] resolve(String id, boolean invalid) {
        Entry entry = entries.get(id);
        if (entry == null) {
            throw new IllegalArgumentException("Unknown byte reference: " + id);
        }
        if (entry.invalid() != invalid) {
            throw new IllegalArgumentException("Byte reference constructor mismatch for " + id);
        }
        return entry.bytes();
    }

    private void lowerProfiles(GeneratedTestModuleSpec spec, Path profilePath) {
        for (Map.Entry<String, TLSProfile> profileEntry : spec.getTlsProfiles().getProfiles().entrySet()) {
            TLSProfile profile = profileEntry.getValue();
            for (Map.Entry<String, List<UserTerm>> field : profile.getRawFields().entrySet()) {
                if ("ExternalPSKKeyPath".equals(field.getKey())) {
                    if (profilePath == null || field.getValue().size() != 1) {
                        throw new IllegalArgumentException("ExternalPSKKeyPath requires one path and a TLSProfile file");
                    }
                    UserTerm term = field.getValue().get(0);
                    String configured = term instanceof UserTerm.StringLiteral literal
                            ? literal.value()
                            : term instanceof UserTerm.Atom atom ? atom.text() : null;
                    if (configured == null || configured.isBlank()) {
                        throw new IllegalArgumentException("ExternalPSKKeyPath must be a nonempty path");
                    }
                    Path keyPath = Path.of(configured);
                    if (!keyPath.isAbsolute()) {
                        keyPath = profilePath.toAbsolutePath().normalize().getParent().resolve(keyPath);
                    }
                    try {
                        byte[] key = Files.readAllBytes(keyPath.normalize());
                        if (key.length == 0) {
                            throw new IllegalArgumentException("ExternalPSKKeyPath must not be empty: " + keyPath);
                        }
                        entries.put(Integer.toString(entries.size()), new Entry(key, false,
                                "TLSProfile." + profileEntry.getKey() + ".ExternalPSKKeyPath"));
                    } catch (IOException e) {
                        throw new IllegalArgumentException("Cannot read ExternalPSKKeyPath: " + keyPath, e);
                    }
                    continue;
                }
                List<UserTerm> lowered = new ArrayList<>();
                for (int index = 0; index < field.getValue().size(); index++) {
                    UserTerm value = field.getValue().get(index);
                    lowered.add(lowerTerm(value, "TLSProfile." + profileEntry.getKey() + "."
                            + field.getKey() + "[" + index + "]"));
                }
                profile.putRawField(field.getKey(), lowered);
                if ("CertificateSignatureAlgorithm".equals(field.getKey()) && lowered.size() == 1) {
                    profile.setCertificateSignatureAlgorithm(lowered.get(0));
                }
                if ("CACertificateSignatureAlgorithm".equals(field.getKey()) && lowered.size() == 1) {
                    profile.setCaCertificateSignatureAlgorithm(lowered.get(0));
                }
                if (lowered.size() == 1 && ByteValueSyntax.containsByteReference(lowered.get(0))) {
                    String reference = lowered.get(0).source();
                    switch (field.getKey()) {
                        case "CACertificateType" -> profile.setCaCertificateType(reference);
                        case "CertificateType" -> profile.setCertificateType(reference);
                        case "PrivateKeyType" -> profile.setPrivateKeyType(reference);
                        default -> { }
                    }
                }
            }
        }
    }

    private void lowerBehavior(GeneratedTestModuleSpec spec) {
        BehaviorDeviationSpecification lowered = new BehaviorDeviationSpecification();
        List<BehaviorSpec> expanded = new BehaviorSpecExpander().expand(
                spec.getBehaviorDeviationSpecification(), spec.getValueDomainsSpec());
        for (int behaviorIndex = 0; behaviorIndex < expanded.size(); behaviorIndex++) {
            BehaviorSpec original = expanded.get(behaviorIndex);
            String location = "BehaviorDeviation." + original.getBehaviorId() + "[" + behaviorIndex + "]";
            BehaviorSpec concrete = new BehaviorSpec();
            concrete.setBehaviorId(original.getBehaviorId());
            concrete.setActionCondition(lowerAction(original.getActionCondition(), location + ".Conditions"));
            List<BehaviorModificationSpec> modifications = new ArrayList<>();
            for (int index = 0; index < original.getModificationSpecs().size(); index++) {
                modifications.add(lowerModification(original.getModificationSpecs().get(index),
                        location + ".Modifications[" + index + "]"));
            }
            concrete.setModificationSpecs(modifications);
            lowered.addBehaviorSpec(concrete);
        }
        spec.setBehaviorDeviationSpecification(lowered);
    }

    private ActionExpression lowerAction(ActionExpression expression, String location) {
        if (expression instanceof ActionExpression.RawMaude raw) {
            rejectRawByteLiteral(raw.text(), location);
        }
        if (expression instanceof ActionExpression.Atom atom) {
            return new ActionExpression.Atom(atom.field(), lowerTerm(atom.value(), location + "." + atom.field()));
        }
        if (expression instanceof ActionExpression.Not not) {
            return new ActionExpression.Not(lowerAction(not.expression(), location + ".not"));
        }
        if (expression instanceof ActionExpression.Binary binary) {
            return new ActionExpression.Binary(binary.operator(),
                    lowerAction(binary.left(), location + ".left"),
                    lowerAction(binary.right(), location + ".right"));
        }
        return expression;
    }

    private BehaviorModificationSpec lowerModification(BehaviorModificationSpec modification, String location) {
        if (modification instanceof BehaviorModificationSpec.RawMaude raw) {
            rejectRawByteLiteral(raw.text(), location);
        }
        if (modification instanceof BehaviorModificationSpec.SetMessage set) {
            return new BehaviorModificationSpec.SetMessage(set.field(),
                    lowerTerm(set.value(), location + ".value"));
        }
        if (modification instanceof BehaviorModificationSpec.SetFeature set) {
            return new BehaviorModificationSpec.SetFeature(set.field(), lowerTerm(set.value(), location + ".value"));
        }
        if (modification instanceof BehaviorModificationSpec.AddMessage add) {
            return new BehaviorModificationSpec.AddMessage(add.field(), lowerTerm(add.value(), location + ".value"));
        }
        if (modification instanceof BehaviorModificationSpec.NoCheck noCheck) {
            return new BehaviorModificationSpec.NoCheck(lowerTerm(noCheck.label(), location + ".label"));
        }
        if (modification instanceof BehaviorModificationSpec.Delay delay) {
            return new BehaviorModificationSpec.Delay(lowerTerm(delay.handshakeType(), location + ".handshakeType"));
        }
        if (modification instanceof BehaviorModificationSpec.Inject inject) {
            return new BehaviorModificationSpec.Inject(lowerTerm(inject.messageType(), location + ".messageType"));
        }
        if (modification instanceof BehaviorModificationSpec.Reorder reorder) {
            return new BehaviorModificationSpec.Reorder(
                    lowerTerm(reorder.firstHandshakeType(), location + ".firstHandshakeType"),
                    lowerTerm(reorder.secondHandshakeType(), location + ".secondHandshakeType"));
        }
        return modification;
    }

    private UserTerm lowerTerm(UserTerm term, String location) {
        if (term instanceof UserTerm.RawMaude raw) {
            rejectRawByteLiteral(raw.text(), location);
        }
        if (ByteValueSyntax.isByteValue(term)) {
            ByteValueSyntax.ByteValue value = ByteValueSyntax.parse(term);
            String id = Integer.toString(entries.size());
            entries.put(id, new Entry(value.bytes(), value.invalid(), location));
            return new UserTerm.Call(value.invalid() ? "invalidByteRef" : "byteRef",
                    List.of(new UserTerm.Atom(id)));
        }
        if (term instanceof UserTerm.Call call) {
            return new UserTerm.Call(call.name(), lowerAll(call.arguments(), location));
        }
        if (term instanceof UserTerm.ListTerm list) {
            return new UserTerm.ListTerm(lowerAll(list.values(), location));
        }
        if (term instanceof UserTerm.BraceTerm brace) {
            return new UserTerm.BraceTerm(lowerAll(brace.values(), location));
        }
        if (term instanceof UserTerm.Dotted dotted) {
            return new UserTerm.Dotted(lowerAll(dotted.parts(), location));
        }
        if (term instanceof UserTerm.Indexed indexed) {
            return new UserTerm.Indexed(indexed.name(), lowerTerm(indexed.index(), location + ".index"));
        }
        return term;
    }

    private static void rejectRawByteLiteral(String text, String location) {
        if (RAW_BYTE_CALL.matcher(text).find()) {
            throw new IllegalArgumentException("byte(...)/invalidByte(...) inside maude(\"...\") "
                    + "cannot be registered at " + location + "; use a DSL value term instead");
        }
    }

    private List<UserTerm> lowerAll(List<UserTerm> terms, String location) {
        List<UserTerm> lowered = new ArrayList<>();
        for (int index = 0; index < terms.size(); index++) {
            lowered.add(lowerTerm(terms.get(index), location + ".arg[" + index + "]"));
        }
        return lowered;
    }

    public record Entry(byte[] bytes, boolean invalid, String location) {
        public Entry {
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }

        public int length() {
            return bytes.length;
        }
    }
}
