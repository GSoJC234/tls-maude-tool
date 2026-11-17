package mta.maude.module;

import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.common.UserTerm;
import mta.user.common.ByteReferenceRegistry;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileLoader;
import mta.user.profile.TLSProfiles;
import mta.user.scenario.ScenarioSpec;
import mta.user.scenario.ScenarioSpecLoader;
import mta.user.valuedomain.ValueDomainsLoader;
import mta.user.valuedomain.ValueDomainsSpec;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;

public class UserScenarioModuleBuilder {

    public static final String PROFILE_FILE = "tlsprofile.dsl";
    public static final String DEVIATION_FILE = "deviation.dsl";
    public static final String BEHAVIOR_FILE = "behavior.dsl";
    public static final String VALUE_DOMAINS_FILE = "valuedomains.dsl";
    public static final String VALUE_DOMAIN_FILE = "valuedomain.dsl";
    public static final String SCENARIO_FILE = "scenario.dsl";

    private final TLSProfileLoader profileLoader;
    private final BehaviorSpecLoader behaviorSpecLoader;
    private final ValueDomainsLoader valueDomainsLoader;
    private final ScenarioSpecLoader scenarioSpecLoader;

    public UserScenarioModuleBuilder() {
        this(new TLSProfileLoader(), new BehaviorSpecLoader(), new ValueDomainsLoader(),
                new ScenarioSpecLoader());
    }

    public UserScenarioModuleBuilder(TLSProfileLoader profileLoader,
                                     BehaviorSpecLoader behaviorSpecLoader,
                                     ValueDomainsLoader valueDomainsLoader,
                                     ScenarioSpecLoader scenarioSpecLoader) {
        this.profileLoader = profileLoader;
        this.behaviorSpecLoader = behaviorSpecLoader;
        this.valueDomainsLoader = valueDomainsLoader;
        this.scenarioSpecLoader = scenarioSpecLoader;
    }

    public GeneratedTestModuleSpec fromDirectory(Path caseDirectory) {
        return fromFiles(
                caseDirectory.resolve(PROFILE_FILE),
                resolveDeviationPath(caseDirectory),
                caseDirectory.resolve(SCENARIO_FILE),
                resolveValueDomainsPath(caseDirectory)
        );
    }

    public GeneratedTestModuleSpec fromFiles(Path profilePath,
                                             Path behaviorPath,
                                             Path scenarioPath) {
        return fromFiles(profilePath, behaviorPath, scenarioPath,
                resolveValueDomainsPath((behaviorPath == null ? profilePath : behaviorPath)
                        .toAbsolutePath().normalize().getParent()));
    }

    public GeneratedTestModuleSpec fromFiles(Path profilePath,
                                             Path behaviorPath,
                                             Path scenarioPath,
                                             Path valueDomainsPath) {
        TLSProfiles profiles = profileLoader.loadTLSProfiles(profilePath);
        BehaviorDeviationSpecification behavior = behaviorPath == null
                ? new BehaviorDeviationSpecification()
                : behaviorSpecLoader.loadBehaviorDeviationSpecification(behaviorPath);
        ValueDomainsSpec valueDomains = valueDomainsPath == null
                ? null
                : valueDomainsLoader.load(valueDomainsPath);
        ScenarioSpec scenarioSpec = scenarioSpecLoader.loadScenarioSpec(scenarioPath);

        GeneratedTestModuleSpec spec = new GeneratedTestModuleSpec();
        spec.setTlsProfiles(profiles);
        spec.setBehaviorDeviationSpecification(behavior);
        spec.setValueDomainsSpec(valueDomains);
        spec.setScenarioSpec(scenarioSpec);
        spec.setByteReferences(ByteReferenceRegistry.lower(spec, profilePath));
        applyDefaults(spec, profilePath.toAbsolutePath().normalize().getParent());
        return spec;
    }

    private Path resolveDeviationPath(Path caseDirectory) {
        Path deviationPath = caseDirectory.resolve(DEVIATION_FILE);
        Path behaviorPath = caseDirectory.resolve(BEHAVIOR_FILE);
        boolean hasDeviation = Files.isRegularFile(deviationPath);
        boolean hasBehavior = Files.isRegularFile(behaviorPath);
        if (hasDeviation && hasBehavior) {
            throw new IllegalArgumentException("Case directory must contain only one of "
                    + DEVIATION_FILE
                    + " or "
                    + BEHAVIOR_FILE
                    + ": "
                    + caseDirectory);
        }
        if (hasDeviation) {
            return deviationPath;
        }
        return hasBehavior ? behaviorPath : null;
    }

    private Path resolveValueDomainsPath(Path caseDirectory) {
        Path plural = caseDirectory.resolve(VALUE_DOMAINS_FILE);
        Path singular = caseDirectory.resolve(VALUE_DOMAIN_FILE);
        boolean hasPlural = Files.isRegularFile(plural);
        boolean hasSingular = Files.isRegularFile(singular);
        if (hasPlural && hasSingular) {
            throw new IllegalArgumentException("Case directory must contain only one of "
                    + VALUE_DOMAINS_FILE
                    + " or "
                    + VALUE_DOMAIN_FILE
                    + ": "
                    + caseDirectory);
        }
        if (hasPlural) {
            return plural;
        }
        return hasSingular ? singular : null;
    }

    public void applyDefaults(GeneratedTestModuleSpec spec, Path searchStart) {
        spec.setBaseLoadPath(defaultBaseLoadPath(searchStart));
        spec.setRunner("runScenario");
        spec.setNat(null);
        spec.setExpectedResultSort("PreList{Scen}");
    }

    public String inferProtocolVersion(TLSProfiles profiles) {
        Set<String> versions = new LinkedHashSet<String>();
        collectProtocolVersion(versions, profiles.getTester());
        collectProtocolVersion(versions, profiles.getTarget());
        if (versions.isEmpty()) {
            if (hasOpaqueVersion(profiles.getTester()) || hasOpaqueVersion(profiles.getTarget())) {
                throw new IllegalArgumentException("TLSProfile Version is opaque in every profile; "
                        + "a concrete Version is needed to select the TLS-12 or TLS-13 formal base model");
            }
            return "TLS-13";
        }
        if (versions.size() > 1) {
            throw new IllegalArgumentException("Conflicting TLS profile versions: " + versions);
        }
        return versions.iterator().next();
    }

    public String defaultBaseLoadPath(Path searchStart) {
        String configuredModelDir = System.getenv("MTA_MAUDE_MODEL_DIR");
        if (configuredModelDir != null && !configuredModelDir.isBlank()) {
            Path base = Path.of(configuredModelDir).resolve("requirements/base.maude")
                    .toAbsolutePath().normalize();
            if (!Files.isRegularFile(base)) {
                throw new IllegalArgumentException("MTA_MAUDE_MODEL_DIR has no requirements/base.maude: "
                        + configuredModelDir);
            }
            return base.toString();
        }

        Path cwd = Path.of("").toAbsolutePath().normalize();
        Path relative = Path.of("requirements", "base.maude");
        for (Path start : List.of(searchStart, cwd)) {
            Path projectRoot = findProjectRoot(start, relative);
            if (projectRoot != null) {
                return projectRoot.resolve(relative).toString();
            }
            projectRoot = findProjectRoot(start, Path.of("maude").resolve(relative));
            if (projectRoot != null) {
                return projectRoot.resolve("maude").resolve(relative).toString();
            }
            Path sibling = start.toAbsolutePath().normalize();
            while (sibling != null) {
                Path candidate = sibling.resolveSibling("tls-maude-model").resolve(relative);
                if (Files.isRegularFile(candidate)) {
                    return candidate.toString();
                }
                sibling = sibling.getParent();
            }
        }
        throw new IllegalArgumentException("Cannot locate current Maude requirements/base.maude; "
                + "set MTA_MAUDE_MODEL_DIR to the tls-maude-model directory");
    }

    private void collectProtocolVersion(Set<String> versions, TLSProfile profile) {
        if (profile == null) {
            return;
        }
        List<UserTerm> values = profile.getRawFields().get("Version");
        if (values == null) {
            return;
        }
        for (UserTerm value : values) {
            if (mta.user.common.ByteValueSyntax.containsByteValue(value)
                    || mta.user.common.ByteValueSyntax.containsByteReference(value)) {
                continue;
            }
            String rendered = renderVersionTerm(value);
            if ("TLS12".equals(rendered) || rendered.contains("TLS-12")) {
                versions.add("TLS-12");
            }
            if ("TLS13".equals(rendered) || rendered.contains("TLS-13")) {
                versions.add("TLS-13");
            }
        }
    }

    private boolean hasOpaqueVersion(TLSProfile profile) {
        if (profile == null) {
            return false;
        }
        List<UserTerm> values = profile.getRawFields().get("Version");
        return values != null && values.stream().anyMatch(value ->
                mta.user.common.ByteValueSyntax.containsByteValue(value)
                        || mta.user.common.ByteValueSyntax.containsByteReference(value));
    }

    private String renderVersionTerm(UserTerm term) {
        if (term instanceof UserTerm.RawMaude rawMaude) {
            return rawMaude.text();
        }
        if (term instanceof UserTerm.StringLiteral literal) {
            return literal.value();
        }
        return term.source();
    }

    private Path findProjectRoot(Path start, Path relativeBasePath) {
        if (start == null) {
            return null;
        }
        Path current = start.toAbsolutePath().normalize();
        if (Files.isRegularFile(current)) {
            current = current.getParent();
        }
        while (current != null) {
            if (Files.exists(current.resolve(relativeBasePath))) {
                return current;
            }
            current = current.getParent();
        }
        return null;
    }
}
