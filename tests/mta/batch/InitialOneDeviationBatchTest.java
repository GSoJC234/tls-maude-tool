package mta.batch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mta.main.Main;
import mta.user.behavior.BehaviorSpecLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.Map;

/** The fixed template is a union of five one-behavior calls, not a product. */
public final class InitialOneDeviationBatchTest {
    private InitialOneDeviationBatchTest() { }

    public static void main(String[] args) throws Exception {
        Path root = Path.of("tests/fixtures/initial/p1-p5");
        Path profile = Path.of("tests/fixtures/benchmarks/patterns-spec-violations/new-bug6/tlsprofile.dsl");
        Path temporary = Files.createTempDirectory("initial-one-deviation-");
        Path maude = temporary.resolve("fake-maude.sh");
        Files.writeString(maude, """
                #!/bin/sh
                cat >/dev/null
                printf 'result PreList{Scen}: (close(N1 . CI))(nil).Scen\\n'
                """);
        Files.setPosixFilePermissions(maude, PosixFilePermissions.fromString("rwx------"));

        BatchScenarioGenerator.Result result = new BatchScenarioGenerator().generate(
                profile, root.resolve("deviation.dsl"), root.resolve("scenario.dsl"),
                root.resolve("valuedomain-tls12.dsl"), temporary.resolve("generated"),
                maude.toString(), 3, null, true, 10);
        if (result.bindingCount() != 5 || result.rawResultCount() != 5
                || result.errorCount() != 0) {
            throw new AssertionError("Expected one runnable Scen per P1-P5 binding: " + result);
        }
        JsonNode manifest = new ObjectMapper().readTree(result.manifestPath().toFile());
        if (!"one_deviation".equals(manifest.path("generation_mode").asText())
                || manifest.path("pattern_bindings").size() != 5) {
            throw new AssertionError("Missing initial pattern provenance: " + manifest);
        }
        Set<String> patterns = Set.of("P1", "P2", "P3", "P4", "P5");
        for (JsonNode invocation : manifest.path("invocations")) {
            if (!patterns.contains(invocation.path("pattern").asText())
                    || !"generated".equals(invocation.path("status").asText())) {
                throw new AssertionError("Incorrect invocation provenance: " + invocation);
            }
            Path concrete = Path.of(invocation.path("directory").asText(), "deviation.dsl");
            var specs = new BehaviorSpecLoader().loadBehaviorDeviationSpecification(concrete)
                    .getBehaviorSpecs();
            if (specs.size() != 1
                    || !specs.get(0).getBehaviorId().equals(invocation.path("behavior_id").asText())) {
                throw new AssertionError("Invocation contains more than one first deviation: " + concrete);
            }
            String concreteText = Files.readString(concrete);
            if ("P5".equals(invocation.path("pattern").asText())) {
                if (!concreteText.contains("Conditions: ruleLabel = injectServer")
                        || concreteText.contains("injectClient")) {
                    throw new AssertionError("P5 must be sent by the tester Server: " + concrete);
                }
            } else if (!concreteText.contains("node = server")) {
                throw new AssertionError("P1-P4 must be sent by the tester Server: " + concrete);
            }
            if (invocation.path("tests").size() != 1
                    || !Files.readString(Path.of(invocation.path("tests").get(0)
                    .path("java_source").asText())).contains("public class ScenarioTest")) {
                throw new AssertionError("Missing compiled Java test: " + invocation);
            }
        }

        Path skippedDomain = temporary.resolve("skip-p2.dsl");
        Files.writeString(skippedDomain,
                Files.readString(root.resolve("valuedomain-tls12.dsl")).replace("""
                  removeNecessaryExtension:
                    - extField: supportedGroups
                      msgType: client_hello
                """, "  removeNecessaryExtension: []\n"));
        BatchScenarioGenerator.Result skipped = new BatchScenarioGenerator().generate(
                profile, root.resolve("deviation.dsl"), root.resolve("scenario.dsl"),
                skippedDomain, temporary.resolve("skipped"), maude.toString(),
                3, null, true, 10);
        JsonNode skippedManifest = new ObjectMapper().readTree(skipped.manifestPath().toFile());
        if (skipped.bindingCount() != 4 || skippedManifest.path("pattern_bindings").path("P2").asInt() != 0) {
            throw new AssertionError("Explicit empty Instances must skip P2: " + skippedManifest);
        }

        Path boundedOutput = temporary.resolve("pattern-bound");
        Main.main(new String[] {"--generate-batch", profile.toString(),
                root.resolve("deviation.dsl").toString(), root.resolve("scenario.dsl").toString(),
                boundedOutput.toString(), "--value-domain", root.resolve("valuedomain-tls12.dsl").toString(),
                "--maude", maude.toString(), "--one-deviation", "true", "--max-results", "3",
                "--max-normal-steps-per-star", "16", "--pattern-step-bound", "P5=14"});
        JsonNode bounded = new ObjectMapper().readTree(
                boundedOutput.resolve("batch-manifest.json").toFile());
        if (bounded.path("pattern_step_bounds").path("P5").asInt() != 14
                || bounded.path("max_normal_steps_per_star").asInt() != 16) {
            throw new AssertionError("Missing pattern-specific bound: " + bounded);
        }
        for (JsonNode invocation : bounded.path("invocations")) {
            int expected = "P5".equals(invocation.path("pattern").asText()) ? 14 : 16;
            Path reduction = Path.of(invocation.path("reduction").asText());
            if (invocation.path("max_normal_steps_per_star").asInt() != expected
                    || !Files.readString(reduction).contains(", 3, " + expected + ") .")) {
                throw new AssertionError("Wrong Maude bound for " + invocation);
            }
        }
        for (Map<String, Integer> invalid : Set.of(Map.of("P5", 0), Map.of("P6", 14))) {
            try {
                new BatchScenarioGenerator().generate(profile, root.resolve("deviation.dsl"),
                        root.resolve("scenario.dsl"), root.resolve("valuedomain-tls12.dsl"),
                        temporary.resolve("invalid-bound"), maude.toString(), 3, null,
                        true, 10, 16, invalid);
                throw new AssertionError("Invalid pattern bound was accepted: " + invalid);
            } catch (IllegalArgumentException expected) {
                if (!expected.getMessage().contains("Invalid pattern step bound")) {
                    throw expected;
                }
            }
        }
        try {
            new BatchScenarioGenerator().generate(profile, root.resolve("deviation.dsl"),
                    root.resolve("scenario.dsl"), root.resolve("valuedomain-tls12.dsl"),
                    temporary.resolve("invalid-mode"), maude.toString(), 3, null,
                    false, 10, 16, Map.of("P5", 14));
            throw new AssertionError("Pattern bound was accepted outside one-deviation mode");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains("--one-deviation true")) {
                throw expected;
            }
        }

        Path unsupportedDomain = temporary.resolve("unsupported-p5.dsl");
        Files.writeString(unsupportedDomain, Files.readString(root.resolve("valuedomain-tls12.dsl"))
                .replace("tls-12-finished", "tls-13-key-update-request"));
        try {
            new BatchScenarioGenerator().generate(profile, root.resolve("deviation.dsl"),
                    root.resolve("scenario.dsl"), unsupportedDomain, temporary.resolve("unsupported"),
                    maude.toString(), 3, null, true, 10);
            throw new AssertionError("Unsupported P5 type must fail before Java generation");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains("P5 message type is not yet executable")) {
                throw expected;
            }
        }

        Files.writeString(maude, """
                #!/bin/sh
                cat >/dev/null
                sleep 4
                """);
        BatchScenarioGenerator.Result timeout = new BatchScenarioGenerator().generate(
                profile, root.resolve("deviation.dsl"), root.resolve("scenario.dsl"),
                root.resolve("valuedomain-tls12.dsl"), temporary.resolve("timed-out"),
                maude.toString(), 3, null, true, 1);
        JsonNode timedOut = new ObjectMapper().readTree(timeout.manifestPath().toFile());
        if (timeout.errorCount() != 5 || timedOut.path("maude_timeout_count").asInt() != 5
                || !"timeout".equals(timedOut.path("invocations").get(0).path("status").asText())) {
            throw new AssertionError("Timeout was conflated with no_solution: " + timedOut);
        }
    }
}
