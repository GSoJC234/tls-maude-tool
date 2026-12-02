package mta.batch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

/** A finite ticket profile gets independent baseline and resume searches. */
public final class LifecycleBatchProjectionTest {
    private LifecycleBatchProjectionTest() { }

    public static void main(String[] args) throws Exception {
        Path temporary = Files.createTempDirectory("lifecycle-batch-");
        Path maude = temporary.resolve("fake-maude.sh");
        Files.writeString(maude, """
                #!/bin/sh
                cat >/dev/null
                printf 'result PreList{Scen}: nil\\n'
                """);
        Files.setPosixFilePermissions(maude, PosixFilePermissions.fromString("rwx------"));
        Path fixed = Path.of("tests/fixtures/initial/p1-p5");
        Path profile = Path.of("tests/fixtures/papers/dy-fuzzer/table2-6/tlsprofile.dsl");
        BatchScenarioGenerator.Result result = new BatchScenarioGenerator().generate(
                profile, fixed.resolve("deviation.dsl"), fixed.resolve("scenario.dsl"),
                fixed.resolve("valuedomain-tls13.dsl"), temporary.resolve("generated"),
                maude.toString(), 3, null, true, 10, 24,
                java.util.Map.of("P1@resume_v3", 30));
        JsonNode manifest = new ObjectMapper().readTree(result.manifestPath().toFile());
        if (result.bindingCount() != 5 || manifest.path("invocation_count").asInt() != 15
                || !"baseline".equals(manifest.at("/invocations/0/lifecycle_mode").asText())
                || !"resume_v3".equals(manifest.at("/invocations/1/lifecycle_mode").asText())
                || !"resume_v3_after_hrr".equals(
                        manifest.at("/invocations/2/lifecycle_mode").asText())
                || manifest.at("/invocations/0/max_normal_steps_per_star").asInt() != 24
                || manifest.at("/invocations/1/max_normal_steps_per_star").asInt() != 30
                || manifest.at("/invocations/2/max_normal_steps_per_star").asInt() != 24) {
            throw new AssertionError("Wrong lifecycle invocation plan: " + manifest);
        }
        Path firstModule = Path.of(manifest.at("/invocations/0/module").asText());
        Path resumedModule = Path.of(manifest.at("/invocations/1/module").asText());
        Path afterHrrModule = Path.of(manifest.at("/invocations/2/module").asText());
        if (Files.readString(firstModule).contains("anyStepWithLifecycle")
                || !Files.readString(resumedModule).contains(
                        "anyStepWithLifecycle(resumeV3Lifecycle)")
                || !Files.readString(resumedModule).contains("@nthHandshake = av[2] and")
                || !Files.readString(afterHrrModule).contains("@clientState = av[V3C-SEC-INIT]")) {
            throw new AssertionError("Source scenario was not projected per search mode");
        }
        if (result.errorCount() != 0) {
            throw new AssertionError("Lifecycle batch generation failed: " + manifest);
        }
    }
}
