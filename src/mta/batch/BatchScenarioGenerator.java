package mta.batch;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import mta.maude.MaudeRunManifest;
import mta.maude.MaudeRunner;
import mta.maude.module.GeneratedTestModuleRenderer;
import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.LifecycleSearchMode;
import mta.maude.module.UserScenarioModuleBuilder;
import mta.maude.result.GeneratedScenarioResultExtractor;
import mta.scenario.ScenarioRunner;
import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorSpec;
import mta.user.behavior.BehaviorSpecExpander;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.common.ByteReferenceRegistry;
import mta.user.common.UserTerm;
import mta.user.exploitability.BehaviorDslRenderer;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileLoader;
import mta.user.profile.TLSProfiles;
import mta.user.profile.TLSRole;
import mta.user.scenario.ScenarioSpec;
import mta.user.scenario.ScenarioSpecLoader;
import mta.user.valuedomain.ValueDomainsLoader;
import mta.user.valuedomain.ValueDomainsSpec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One Maude invocation per concrete value-domain binding. No target is started here. */
public final class BatchScenarioGenerator {
    private static final Pattern BYTE_REFERENCE = Pattern.compile("(invalidByteRef|byteRef)\\(([0-9]+)\\)");
    // Build provenance is not part of the generated Java test. Removing only this
    // field preserves the existing fingerprint for every preexisting profile byte.
    private static final Pattern DOCKERFILE_PATH_LINE = Pattern.compile(
            "(?m)^[ \\t]*DockerfilePath[ \\t]*:[^\\r\\n]*(?:\\r\\n|\\n|\\r|$)");
    private final UserScenarioModuleBuilder builder = new UserScenarioModuleBuilder();
    private final GeneratedTestModuleRenderer renderer = new GeneratedTestModuleRenderer();
    private final GeneratedScenarioResultExtractor extractor = new GeneratedScenarioResultExtractor();
    private final BehaviorSpecExpander expander = new BehaviorSpecExpander();
    private final ObjectMapper json = new ObjectMapper();

    public Result generate(Path profilePath, Path deviationPath, Path scenarioPath,
                           Path valueDomainPath, Path outputDirectory, String maudeExecutable,
                           int maxResults) {
        return generate(profilePath, deviationPath, scenarioPath, valueDomainPath, outputDirectory,
                maudeExecutable, maxResults, null);
    }

    public Result generate(Path profilePath, Path deviationPath, Path scenarioPath,
                           Path valueDomainPath, Path outputDirectory, String maudeExecutable,
                           int maxResults, Path eligibilityResultPath) {
        return generate(profilePath, deviationPath, scenarioPath, valueDomainPath,
                outputDirectory, maudeExecutable, maxResults, eligibilityResultPath, false);
    }

    public Result generate(Path profilePath, Path deviationPath, Path scenarioPath,
                           Path valueDomainPath, Path outputDirectory, String maudeExecutable,
                           int maxResults, Path eligibilityResultPath, boolean oneDeviation) {
        return generate(profilePath, deviationPath, scenarioPath, valueDomainPath, outputDirectory,
                maudeExecutable, maxResults, eligibilityResultPath, oneDeviation, 120);
    }

    public Result generate(Path profilePath, Path deviationPath, Path scenarioPath,
                           Path valueDomainPath, Path outputDirectory, String maudeExecutable,
                           int maxResults, Path eligibilityResultPath, boolean oneDeviation,
                           int maudeTimeoutSeconds) {
        return generate(profilePath, deviationPath, scenarioPath, valueDomainPath,
                outputDirectory, maudeExecutable, maxResults, eligibilityResultPath,
                oneDeviation, maudeTimeoutSeconds, null);
    }

    public Result generate(Path profilePath, Path deviationPath, Path scenarioPath,
                           Path valueDomainPath, Path outputDirectory, String maudeExecutable,
                           int maxResults, Path eligibilityResultPath, boolean oneDeviation,
                           int maudeTimeoutSeconds, Integer maxNormalStepsPerStar) {
        return generate(profilePath, deviationPath, scenarioPath, valueDomainPath,
                outputDirectory, maudeExecutable, maxResults, eligibilityResultPath,
                oneDeviation, maudeTimeoutSeconds, maxNormalStepsPerStar, Map.of());
    }

    public Result generate(Path profilePath, Path deviationPath, Path scenarioPath,
                           Path valueDomainPath, Path outputDirectory, String maudeExecutable,
                           int maxResults, Path eligibilityResultPath, boolean oneDeviation,
                           int maudeTimeoutSeconds, Integer maxNormalStepsPerStar,
                           Map<String, Integer> patternStepBounds) {
        return generate(profilePath, deviationPath, scenarioPath, valueDomainPath,
                outputDirectory, maudeExecutable, maxResults, eligibilityResultPath,
                oneDeviation, maudeTimeoutSeconds, maxNormalStepsPerStar,
                patternStepBounds, null);
    }

    public Result generate(Path profilePath, Path deviationPath, Path scenarioPath,
                           Path valueDomainPath, Path outputDirectory, String maudeExecutable,
                           int maxResults, Path eligibilityResultPath, boolean oneDeviation,
                           int maudeTimeoutSeconds, Integer maxNormalStepsPerStar,
                           Map<String, Integer> patternStepBounds, String httpProbeAlias) {
        if (maxResults <= 0) {
            throw new IllegalArgumentException("--max-results requires a positive integer");
        }
        if (maudeTimeoutSeconds <= 0) {
            throw new IllegalArgumentException("--maude-timeout-seconds requires a positive integer");
        }
        if (maxNormalStepsPerStar != null && maxNormalStepsPerStar < 0) {
            throw new IllegalArgumentException("--max-normal-steps-per-star requires a nonnegative integer");
        }
        if (patternStepBounds == null) {
            throw new IllegalArgumentException("Pattern step bounds must not be null");
        }
        if (!patternStepBounds.isEmpty() && (!oneDeviation || maxNormalStepsPerStar == null)) {
            throw new IllegalArgumentException("--pattern-step-bound requires --one-deviation true "
                    + "and --max-normal-steps-per-star");
        }
        for (Map.Entry<String, Integer> override : patternStepBounds.entrySet()) {
            String[] selector = override.getKey().split("@", -1);
            boolean validMode = selector.length == 1 || (selector.length == 2
                    && java.util.Arrays.stream(LifecycleSearchMode.values())
                    .anyMatch(mode -> mode.manifestValue().equals(selector[1])));
            if (!validMode || !InitialPatternTemplate.emptyCoverage().containsKey(selector[0])
                    || override.getValue() == null || override.getValue() <= 0) {
                throw new IllegalArgumentException("Invalid pattern step bound: " + override);
            }
        }
        patternStepBounds = Collections.unmodifiableMap(new LinkedHashMap<>(patternStepBounds));
        TLSProfiles profiles = new TLSProfileLoader().loadTLSProfiles(profilePath);
        TLSProfile tester = profiles.getTester();
        TLSProfile target = profiles.getTarget();
        if (tester == null || target == null || tester.getTlsRole() == null) {
            throw new IllegalArgumentException("Batch generation requires tester and target TLS profiles");
        }
        if (httpProbeAlias != null && (httpProbeAlias.isBlank()
                || tester.getTlsRole() != TLSRole.Client)) {
            throw new IllegalArgumentException("HTTP probe requires a client tester and connection alias");
        }
        BehaviorDeviationSpecification template = deviationPath == null
                ? new BehaviorDeviationSpecification()
                : new BehaviorSpecLoader().loadBehaviorDeviationSpecification(deviationPath);
        ValueDomainsSpec valueDomains = valueDomainPath == null
                ? null : new ValueDomainsLoader().load(valueDomainPath);
        ScenarioSpec scenario = new ScenarioSpecLoader().loadScenarioSpec(scenarioPath);
        if (oneDeviation) {
            if (deviationPath == null || valueDomains == null) {
                throw new IllegalArgumentException(
                        "--one-deviation true requires the fixed deviation.dsl and valuedomain.dsl");
            }
            InitialPatternTemplate.validate(template, scenario);
        }
        List<LifecycleSearchMode> lifecycleModes = LifecycleSearchPlanner.modes(
                profiles, scenario, oneDeviation);
        String profileSource = read(profilePath);
        String profileHash = hash(profileSource);
        String fingerprintProfileHash = hash(DOCKERFILE_PATH_LINE.matcher(profileSource).replaceAll(""));
        ProfileEligibility eligibility = readEligibility(eligibilityResultPath, profileHash);
        if (!"unsupported".equals(eligibility.status()) && lifecycleModes.size() > 1
                && maxNormalStepsPerStar == null) {
            throw new IllegalArgumentException("Implicit lifecycle search requires "
                    + "--max-normal-steps-per-star");
        }
        List<Binding> bindings = "unsupported".equals(eligibility.status())
                ? List.of() : oneDeviation
                        ? enumerateOneDeviation(template, valueDomains, tester.getTlsRole())
                        : enumerate(template, valueDomains);
        List<SearchRequest> searches = new ArrayList<>();
        for (int bindingIndex = 0; bindingIndex < bindings.size(); bindingIndex++) {
            for (LifecycleSearchMode mode : lifecycleModes) {
                searches.add(new SearchRequest(bindingIndex, bindings.get(bindingIndex), mode));
            }
        }
        Map<String, Integer> patternBindings = oneDeviation
                ? InitialPatternTemplate.emptyCoverage() : new LinkedHashMap<>();
        if (oneDeviation) {
            for (Binding binding : bindings) {
                String behaviorId = binding.behavior().getBehaviorSpecs().get(0).getBehaviorId();
                String pattern = InitialPatternTemplate.patternFor(behaviorId);
                patternBindings.merge(pattern, 1, Integer::sum);
            }
        }
        String deviationHash = deviationPath == null ? null : hash(read(deviationPath));
        String scenarioHash = hash(read(scenarioPath));
        String valueDomainHash = valueDomainPath == null ? null : hash(read(valueDomainPath));
        String targetName = target.getLibraryName() == null ? "" : target.getLibraryName();
        String targetVersion = target.getLibraryVersion() == null ? "" : target.getLibraryVersion();

        List<Map<String, Object>> invocations = new ArrayList<>();
        Map<String, String> firstTestByFingerprint = new LinkedHashMap<>();
        int rawResults = 0;
        int uniqueScenarios = 0;
        int errors = 0;
        int timedOut = 0;
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("schema_version", 1);
        manifest.put("generation_mode", oneDeviation ? "one_deviation" : "cartesian");
        if (httpProbeAlias != null) {
            manifest.put("http_probe_alias", httpProbeAlias);
        }
        if (oneDeviation) {
            manifest.put("pattern_bindings", patternBindings);
        }
        manifest.put("target", Map.of("library", targetName, "version", targetVersion,
                "role", target.getTlsRole() == null ? "" : target.getTlsRole().name()));
        manifest.put("profile_eligibility", eligibility.status());
        manifest.put("profile_eligibility_reason", eligibility.reason());
        manifest.put("excluded_profile_count", "unsupported".equals(eligibility.status()) ? 1 : 0);
        manifest.put("inputs", Map.of("tlsprofile", profileHash, "scenario", scenarioHash));
        manifest.put("deviation_sha256", deviationHash);
        manifest.put("valuedomain_sha256", valueDomainHash);
        manifest.put("max_results_per_maude_call", maxResults);
        manifest.put("maude_timeout_seconds_per_call", maudeTimeoutSeconds);
        manifest.put("search_scope", maxNormalStepsPerStar == null ? "unbounded" : "bounded");
        manifest.put("max_normal_steps_per_star", maxNormalStepsPerStar);
        manifest.put("pattern_step_bounds", patternStepBounds);
        manifest.put("binding_count", bindings.size());
        manifest.put("invocation_count", searches.size());
        manifest.put("lifecycle_modes", lifecycleModes.stream()
                .map(LifecycleSearchMode::manifestValue).toList());
        manifest.put("invocations", invocations);
        Path manifestPath = outputDirectory.resolve("batch-manifest.json");
        updateProgress(manifest, manifestPath, rawResults, uniqueScenarios,
                firstTestByFingerprint.size(), errors, timedOut);
        for (int index = 0; index < searches.size(); index++) {
            SearchRequest search = searches.get(index);
            Binding binding = search.binding();
            String invocationId = String.format("invocation-%06d", index);
            Path invocationDirectory = outputDirectory.resolve(invocationId);
            Map<String, Object> invocation = new LinkedHashMap<>();
            invocation.put("id", invocationId);
            invocation.put("binding_index", search.bindingIndex());
            invocation.put("lifecycle_mode", search.mode().manifestValue());
            invocation.put("binding", binding.sources());
            String pattern = null;
            if (oneDeviation) {
                String behaviorId = binding.behavior().getBehaviorSpecs().get(0).getBehaviorId();
                pattern = InitialPatternTemplate.patternFor(behaviorId);
                invocation.put("pattern", pattern);
                invocation.put("behavior_id", behaviorId);
            }
            Integer effectiveBound = pattern == null ? maxNormalStepsPerStar
                    : patternStepBounds.getOrDefault(pattern + "@" + search.mode().manifestValue(),
                    patternStepBounds.getOrDefault(pattern, maxNormalStepsPerStar));
            invocation.put("max_normal_steps_per_star", effectiveBound);
            invocation.put("directory", invocationDirectory.toString());
            invocations.add(invocation);
            try {
                Files.createDirectories(invocationDirectory);
                Path concreteDeviation = null;
                if (deviationPath != null) {
                    concreteDeviation = invocationDirectory.resolve("deviation.dsl");
                    Files.writeString(concreteDeviation, new BehaviorDslRenderer().render(binding.behavior()),
                            StandardCharsets.UTF_8);
                }
                GeneratedTestModuleSpec spec = builder.fromFiles(profilePath, concreteDeviation,
                        scenarioPath, null);
                spec.setLifecycleSearchMode(search.mode());
                MaudeRunManifest maudeManifest = spec.toRunManifest();
                maudeManifest.setMaxResults(maxResults);
                maudeManifest.setMaxNormalStepsPerStar(effectiveBound);
                Path module = invocationDirectory.resolve("generated-scenario.maude");
                Path reduction = invocationDirectory.resolve("reduction-command.maude");
                Path log = invocationDirectory.resolve("maude.log");
                Files.writeString(module, renderer.render(spec), StandardCharsets.UTF_8);
                Files.writeString(reduction, maudeManifest.toReductionCommand() + "\n", StandardCharsets.UTF_8);
                invocation.put("module", module.toString());
                invocation.put("reduction", reduction.toString());
                invocation.put("log", log.toString());
                new MaudeRunner(maudeExecutable).execute(module, spec.getModuleName(),
                        maudeManifest, log, maudeTimeoutSeconds);
                List<String> raw = extractor.extractRawTesterScenarios(read(log));
                List<String> distinct = new ArrayList<>(new LinkedHashSet<>(raw));
                rawResults += raw.size();
                uniqueScenarios += distinct.size();
                invocation.put("raw_result_count", raw.size());
                invocation.put("unique_scen_count", distinct.size());
                invocation.put("status", distinct.isEmpty()
                        ? (effectiveBound == null ? "no_solution" : "no_solution_within_bound")
                        : (effectiveBound == null ? "generated" : "generated_within_bound"));
                List<Map<String, Object>> tests = new ArrayList<>();
                invocation.put("tests", tests);
                for (int scenIndex = 0; scenIndex < distinct.size(); scenIndex++) {
                    String testId = invocationId + "-scen-" + scenIndex;
                    Path scen = invocationDirectory.resolve("scenario_" + scenIndex + ".tester_scenario");
                    Files.writeString(scen, distinct.get(scenIndex) + "\n", StandardCharsets.UTF_8);
                    String javaSource = prepareJava(scen, profilePath, concreteDeviation,
                            tester, httpProbeAlias);
                    Path source = invocationDirectory.resolve("test_" + scenIndex).resolve("ScenarioTest.java");
                    Files.createDirectories(source.getParent());
                    Files.writeString(source, javaSource, StandardCharsets.UTF_8);
                    String fingerprint = fingerprint(javaSource, fingerprintProfileHash,
                            distinct.get(scenIndex), spec.getByteReferences());
                    String first = firstTestByFingerprint.putIfAbsent(fingerprint, testId);
                    Map<String, Object> test = new LinkedHashMap<>();
                    test.put("id", testId);
                    test.put("scen", scen.toString());
                    test.put("java_source", source.toString());
                    if (httpProbeAlias != null) {
                        test.put("java_source_sha256", hash(javaSource));
                    }
                    test.put("fingerprint", fingerprint);
                    test.put("duplicate_of", first);
                    tests.add(test);
                }
            } catch (MaudeRunner.MaudeTimeoutException timeout) {
                invocation.put("status", "timeout");
                invocation.put("error", timeout.toString());
                timedOut++;
                errors++;
            } catch (RuntimeException | IOException failure) {
                invocation.put("status", "generation_error");
                invocation.put("error", failure.toString());
                errors++;
            } finally {
                updateProgress(manifest, manifestPath, rawResults, uniqueScenarios,
                        firstTestByFingerprint.size(), errors, timedOut);
            }
        }
        return new Result(manifestPath, bindings.size(), rawResults, uniqueScenarios,
                firstTestByFingerprint.size(), errors);
    }

    private void updateProgress(Map<String, Object> manifest, Path path,
                                int rawResults, int uniqueScenarios, int uniqueJavaTests,
                                int errors, int timedOut) {
        manifest.put("raw_result_count", rawResults);
        manifest.put("unique_scen_count_within_calls", uniqueScenarios);
        manifest.put("unique_java_test_count", uniqueJavaTests);
        manifest.put("generation_error_count", errors);
        manifest.put("maude_timeout_count", timedOut);
        try {
            Files.createDirectories(path.getParent());
            Path pending = path.resolveSibling(path.getFileName() + ".tmp");
            json.writerWithDefaultPrettyPrinter().writeValue(pending.toFile(), manifest);
            try {
                Files.move(pending, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(pending, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write batch manifest: " + path, e);
        }
    }

    private List<Binding> enumerate(BehaviorDeviationSpecification template, ValueDomainsSpec domains) {
        List<Binding> bindings = new ArrayList<>();
        bindings.add(new Binding(new BehaviorDeviationSpecification(), new LinkedHashMap<>()));
        for (BehaviorSpec behavior : template.getBehaviorSpecs()) {
            List<Map<String, UserTerm>> choices = expander.concreteBindings(behavior, domains);
            List<BehaviorSpec> concrete = expander.expand(behavior, domains);
            List<Binding> next = new ArrayList<>();
            for (Binding current : bindings) {
                for (int index = 0; index < choices.size(); index++) {
                    BehaviorDeviationSpecification specification = new BehaviorDeviationSpecification();
                    current.behavior().getBehaviorSpecs().forEach(specification::addBehaviorSpec);
                    specification.addBehaviorSpec(concrete.get(index));
                    Map<String, Map<String, String>> sources = new LinkedHashMap<>(current.sources());
                    Map<String, String> values = new LinkedHashMap<>();
                    choices.get(index).forEach((name, value) -> values.put(name, value.source()));
                    sources.put(behavior.getBehaviorId(), values);
                    next.add(new Binding(specification, sources));
                }
            }
            bindings = next;
        }
        return bindings;
    }

    /** The initial cohort is a union of P1-P5 bindings, never their Cartesian product. */
    private List<Binding> enumerateOneDeviation(BehaviorDeviationSpecification template,
                                                ValueDomainsSpec domains,
                                                TLSRole testerRole) {
        List<Binding> bindings = new ArrayList<>();
        for (BehaviorSpec behavior : template.getBehaviorSpecs()) {
            List<Map<String, UserTerm>> choices = expander.concreteBindings(behavior, domains);
            List<BehaviorSpec> concrete = expander.expand(behavior, domains);
            for (int index = 0; index < choices.size(); index++) {
                BehaviorDeviationSpecification specification = new BehaviorDeviationSpecification();
                BehaviorSpec selected = concrete.get(index);
                InitialPatternTemplate.specializeForTester(selected, testerRole);
                specification.addBehaviorSpec(selected);
                Map<String, String> values = new LinkedHashMap<>();
                choices.get(index).forEach((name, value) -> values.put(name, value.source()));
                Map<String, Map<String, String>> sources = new LinkedHashMap<>();
                sources.put(behavior.getBehaviorId(), values);
                bindings.add(new Binding(specification, sources));
            }
        }
        return bindings;
    }

    private String prepareJava(Path scen, Path profile, Path concreteDeviation, TLSProfile tester,
                               String httpProbeAlias) {
        String mode = tester.getTlsRole().name().toLowerCase();
        int port = tester.getPort() == null ? 4433 : tester.getPort();
        ScenarioRunner runner = new ScenarioRunner(scen, mode,
                tester.getIp() == null ? "127.0.0.1" : tester.getIp(), port,
                tester.getCaCertificatePath(), tester.getCertificatePath(), tester.getPrivateKeyPath(),
                Path.of("resources/tls-attacker/default_config.xml").toAbsolutePath().normalize(),
                scen.getParent(), profile, profile, concreteDeviation, null);
        if (httpProbeAlias != null) {
            runner.withHttpProbe(httpProbeAlias);
        }
        return runner.prepareJavaTestCase();
    }

    private String fingerprint(String javaSource, String profileHash, String scen,
                               ByteReferenceRegistry references) {
        // Different model traces can compile to the same executable test. Only the
        // executable source, profile, and resolved byte references identify a test.
        StringBuilder identity = new StringBuilder(profileHash).append('\n').append(javaSource);
        Matcher matcher = BYTE_REFERENCE.matcher(scen);
        Set<String> seen = new LinkedHashSet<>();
        while (matcher.find()) {
            String key = matcher.group(1) + ":" + matcher.group(2);
            if (seen.add(key)) {
                if (references == null) {
                    throw new IllegalArgumentException("Missing byte reference registry for " + key);
                }
                identity.append('\n').append(key).append(':')
                        .append(HexFormat.of().formatHex(references.resolve(matcher.group(2),
                                "invalidByteRef".equals(matcher.group(1)))));
            }
        }
        return hash(identity.toString());
    }

    private String read(Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read " + path, e);
        }
    }

    private ProfileEligibility readEligibility(Path path, String profileHash) {
        if (path == null) {
            return new ProfileEligibility("not_checked", "");
        }
        try {
            JsonNode response = json.readTree(path.toFile());
            String status = response.path("status").asText();
            if (!"supported".equals(status) && !"unsupported".equals(status)) {
                throw new IllegalArgumentException("Invalid TLS-Library profile status: " + status);
            }
            if (!profileHash.equals(response.path("profile_sha256").asText())) {
                throw new IllegalArgumentException("TLS-Library profile check is for a different TLS profile: "
                        + path);
            }
            return new ProfileEligibility(status, response.path("reason").asText(""));
        } catch (IOException e) {
            throw new IllegalArgumentException("Cannot read TLS-Library profile check: " + path, e);
        }
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private record Binding(BehaviorDeviationSpecification behavior,
                           Map<String, Map<String, String>> sources) { }

    private record SearchRequest(int bindingIndex, Binding binding,
                                 LifecycleSearchMode mode) { }

    private record ProfileEligibility(String status, String reason) { }

    public record Result(Path manifestPath, int bindingCount, int rawResultCount,
                         int uniqueScenCount, int uniqueJavaTestCount, int errorCount) { }
}
