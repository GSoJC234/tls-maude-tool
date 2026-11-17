package mta.batch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Verifies separate calls, provenance, and deduplication without a TLS target. */
public final class BatchScenarioGeneratorTest {
    private BatchScenarioGeneratorTest() { }

    public static void main(String[] args) throws Exception {
        Path temporary = Files.createTempDirectory("maude-batch-test-");
        Path deviation = temporary.resolve("deviation.dsl");
        Path values = temporary.resolve("valuedomain.dsl");
        Path maude = temporary.resolve("fake-maude.sh");
        Files.writeString(deviation, """
                BehaviorDeviationSpecification:
                  - BehaviorId: deviation1
                    Parameters: $msgType : TLSMsgType
                    Conditions: event = send and ruleMsgType = $msgType
                    Modifications: skip()
                """);
        Files.writeString(values, """
                ValueDomains:
                  TLSMsgType: [client_hello, server_hello]
                Instances:
                  deviation1:
                    - msgType: oneOf(oneOf(client_hello, server_hello))
                """);
        Files.writeString(maude, """
                #!/bin/sh
                cat >/dev/null
                printf 'result PreList{Scen}: (close(N1 . CI))(close(N1 . CI))(nil).Scen\\n'
                """);
        Files.setPosixFilePermissions(maude, PosixFilePermissions.fromString("rwx------"));
        Path profile = Path.of("tests/fixtures/papers/proinspector/table1-1/tlsprofile.dsl");
        Path scenario = Path.of("tests/fixtures/papers/proinspector/table1-1/scenario.dsl");
        BatchScenarioGenerator.Result result = new BatchScenarioGenerator().generate(
                profile, deviation, scenario, values, temporary.resolve("generated"),
                maude.toString(), 3);
        if (result.bindingCount() != 2 || result.rawResultCount() != 4
                || result.uniqueScenCount() != 2 || result.uniqueJavaTestCount() != 1
                || result.errorCount() != 0) {
            throw new AssertionError("Unexpected batch result: " + result);
        }
        JsonNode manifest = new ObjectMapper().readTree(result.manifestPath().toFile());
        if (!"server_hello".equals(manifest.at("/invocations/1/binding/deviation1/msgType").asText())
                || !"generated".equals(manifest.at("/invocations/0/status").asText())
                || !"invocation-000000-scen-0".equals(
                        manifest.at("/invocations/1/tests/0/duplicate_of").asText())) {
            throw new AssertionError("Incorrect binding or deduplication manifest: " + manifest);
        }
        Path source = temporary.resolve("generated/invocation-000000/test_0/ScenarioTest.java");
        if (!Files.readString(source).contains("public class ScenarioTest")) {
            throw new AssertionError("The compiled Java test was not preserved");
        }

        Files.writeString(maude, """
                #!/bin/sh
                cat >/dev/null
                printf 'result PreList{Scen}: (nil).Scen\\n'
                """);
        BatchScenarioGenerator.Result empty = new BatchScenarioGenerator().generate(
                profile, deviation, scenario, values, temporary.resolve("no-solution"),
                maude.toString(), 3);
        if (empty.bindingCount() != 2 || empty.rawResultCount() != 0
                || empty.uniqueJavaTestCount() != 0 || empty.errorCount() != 0) {
            throw new AssertionError("No-solution binding was counted as a Java test: " + empty);
        }
        JsonNode emptyManifest = new ObjectMapper().readTree(empty.manifestPath().toFile());
        if (!"no_solution".equals(emptyManifest.at("/invocations/0/status").asText())) {
            throw new AssertionError("Missing no-solution status: " + emptyManifest);
        }

        Path eligibility = temporary.resolve("profile-check.json");
        String profileHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(Files.readAllBytes(profile)));
        Files.writeString(eligibility, "{\"status\":\"unsupported\",\"reason\":\"missing option\","
                + "\"profile_sha256\":\"" + profileHash + "\"}\n");
        BatchScenarioGenerator.Result excluded = new BatchScenarioGenerator().generate(
                profile, deviation, scenario, values, temporary.resolve("excluded"),
                maude.toString(), 3, eligibility);
        JsonNode excludedManifest = new ObjectMapper().readTree(excluded.manifestPath().toFile());
        if (excluded.bindingCount() != 0 || excludedManifest.path("excluded_profile_count").asInt() != 1
                || excludedManifest.path("unique_java_test_count").asInt() != 0) {
            throw new AssertionError("Unsupported profile entered generation denominator: " + excludedManifest);
        }
    }
}
