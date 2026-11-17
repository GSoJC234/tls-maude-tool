package mta.batch;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import mta.maude.MaudeRunManifest;
import mta.maude.MaudeRunner;
import mta.maude.module.GeneratedTestModuleRenderer;
import mta.maude.module.GeneratedTestModuleSpec;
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
import mta.user.valuedomain.ValueDomainsLoader;
import mta.user.valuedomain.ValueDomainsSpec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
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
        if (maxResults <= 0) {
            throw new IllegalArgumentException("--max-results requires a positive integer");
        }
        TLSProfiles profiles = new TLSProfileLoader().loadTLSProfiles(profilePath);
        TLSProfile tester = profiles.getTester();
        TLSProfile target = profiles.getTarget();
        if (tester == null || target == null || tester.getTlsRole() == null) {
            throw new IllegalArgumentException("Batch generation requires tester and target TLS profiles");
        }
        BehaviorDeviationSpecification template = deviationPath == null
                ? new BehaviorDeviationSpecification()
                : new BehaviorSpecLoader().loadBehaviorDeviationSpecification(deviationPath);
        ValueDomainsSpec valueDomains = valueDomainPath == null
                ? null : new ValueDomainsLoader().load(valueDomainPath);
        String profileHash = hash(read(profilePath));
        ProfileEligibility eligibility = readEligibility(eligibilityResultPath, profileHash);
        List<Binding> bindings = "unsupported".equals(eligibility.status())
                ? List.of() : enumerate(template, valueDomains);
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
        for (int index = 0; index < bindings.size(); index++) {
            Binding binding = bindings.get(index);
            String invocationId = String.format("invocation-%06d", index);
            Path invocationDirectory = outputDirectory.resolve(invocationId);
            Map<String, Object> invocation = new LinkedHashMap<>();
            invocation.put("id", invocationId);
            invocation.put("binding", binding.sources());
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
                MaudeRunManifest maudeManifest = spec.toRunManifest();
                maudeManifest.setMaxResults(maxResults);
                Path module = invocationDirectory.resolve("generated-scenario.maude");
                Path reduction = invocationDirectory.resolve("reduction-command.maude");
                Path log = invocationDirectory.resolve("maude.log");
                Files.writeString(module, renderer.render(spec), StandardCharsets.UTF_8);
                Files.writeString(reduction, maudeManifest.toReductionCommand() + "\n", StandardCharsets.UTF_8);
                invocation.put("module", module.toString());
                invocation.put("reduction", reduction.toString());
                invocation.put("log", log.toString());
                new MaudeRunner(maudeExecutable).execute(module, spec.getModuleName(), maudeManifest, log);
                List<String> raw = extractor.extractRawTesterScenarios(read(log));
                List<String> distinct = new ArrayList<>(new LinkedHashSet<>(raw));
                rawResults += raw.size();
                uniqueScenarios += distinct.size();
                invocation.put("raw_result_count", raw.size());
                invocation.put("unique_scen_count", distinct.size());
                invocation.put("status", distinct.isEmpty() ? "no_solution" : "generated");
                List<Map<String, Object>> tests = new ArrayList<>();
                invocation.put("tests", tests);
                for (int scenIndex = 0; scenIndex < distinct.size(); scenIndex++) {
                    String testId = invocationId + "-scen-" + scenIndex;
                    Path scen = invocationDirectory.resolve("scenario_" + scenIndex + ".tester_scenario");
                    Files.writeString(scen, distinct.get(scenIndex) + "\n", StandardCharsets.UTF_8);
                    String javaSource = prepareJava(scen, profilePath, concreteDeviation, tester);
                    Path source = invocationDirectory.resolve("test_" + scenIndex).resolve("ScenarioTest.java");
                    Files.createDirectories(source.getParent());
                    Files.writeString(source, javaSource, StandardCharsets.UTF_8);
                    String fingerprint = fingerprint(javaSource, profileHash,
                            distinct.get(scenIndex), spec.getByteReferences());
                    String first = firstTestByFingerprint.putIfAbsent(fingerprint, testId);
                    Map<String, Object> test = new LinkedHashMap<>();
                    test.put("id", testId);
                    test.put("scen", scen.toString());
                    test.put("java_source", source.toString());
                    test.put("fingerprint", fingerprint);
                    test.put("duplicate_of", first);
                    tests.add(test);
                }
            } catch (RuntimeException | IOException failure) {
                invocation.put("status", "generation_error");
                invocation.put("error", failure.toString());
                errors++;
            }
        }
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("schema_version", 1);
        manifest.put("target", Map.of("library", targetName, "version", targetVersion,
                "role", target.getTlsRole() == null ? "" : target.getTlsRole().name()));
        manifest.put("profile_eligibility", eligibility.status());
        manifest.put("profile_eligibility_reason", eligibility.reason());
        manifest.put("excluded_profile_count", "unsupported".equals(eligibility.status()) ? 1 : 0);
        manifest.put("inputs", Map.of("tlsprofile", profileHash, "scenario", scenarioHash));
        manifest.put("deviation_sha256", deviationHash);
        manifest.put("valuedomain_sha256", valueDomainHash);
        manifest.put("max_results_per_maude_call", maxResults);
        manifest.put("binding_count", bindings.size());
        manifest.put("raw_result_count", rawResults);
        manifest.put("unique_scen_count_within_calls", uniqueScenarios);
        manifest.put("unique_java_test_count", firstTestByFingerprint.size());
        manifest.put("generation_error_count", errors);
        manifest.put("invocations", invocations);
        Path manifestPath = outputDirectory.resolve("batch-manifest.json");
        try {
            Files.createDirectories(outputDirectory);
            json.writerWithDefaultPrettyPrinter().writeValue(manifestPath.toFile(), manifest);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write batch manifest: " + manifestPath, e);
        }
        return new Result(manifestPath, bindings.size(), rawResults, uniqueScenarios,
                firstTestByFingerprint.size(), errors);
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

    private String prepareJava(Path scen, Path profile, Path concreteDeviation, TLSProfile tester) {
        String mode = tester.getTlsRole().name().toLowerCase();
        int port = tester.getPort() == null ? 4433 : tester.getPort();
        ScenarioRunner runner = new ScenarioRunner(scen, mode,
                tester.getIp() == null ? "127.0.0.1" : tester.getIp(), port,
                tester.getCaCertificatePath(), tester.getCertificatePath(), tester.getPrivateKeyPath(),
                Path.of("resources/tls-attacker/default_config.xml").toAbsolutePath().normalize(),
                scen.getParent(), profile, profile, concreteDeviation, null);
        return runner.prepareJavaTestCase();
    }

    private String fingerprint(String javaSource, String profileHash, String scen,
                               ByteReferenceRegistry references) {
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

    private record ProfileEligibility(String status, String reason) { }

    public record Result(Path manifestPath, int bindingCount, int rawResultCount,
                         int uniqueScenCount, int uniqueJavaTestCount, int errorCount) { }
}
