package mta.user.followup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import mta.user.behavior.BehaviorModificationSpec;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.scenario.ScenarioSpecLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Exercises the first-deviation-to-handshake DSL boundary without Maude. */
public final class FollowupDslGeneratorTest {
    private FollowupDslGeneratorTest() { }

    public static void main(String[] args) throws Exception {
        Path temporary = Files.createTempDirectory("followup-dsl-");
        Path input = Files.createDirectory(temporary.resolve("inputs"));
        Files.copy(Path.of("tests/fixtures/benchmarks/patterns-cve/cve-2026-25834/"
                + "spec-violation/tlsprofile.dsl"), input.resolve("tlsprofile.dsl"));
        Files.writeString(input.resolve("deviation.dsl"), """
                BehaviorDeviationSpecification:
                  - BehaviorId: changeMessageFieldValues
                    Conditions: event = send and ruleMsgType = server_key_exchange and node = server
                    Modifications: setM(serverKeyExchangeAlgorithm, ecdsa_sha224)
                """);
        Files.copy(Path.of("tests/fixtures/initial/p1-p5/scenario.dsl"),
                input.resolve("scenario.dsl"));
        Path registry = temporary.resolve("d5.json");
        Files.writeString(registry, """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "ske-pair-v1",
                    "accepted_field": "serverKeyExchangeAlgorithm",
                    "key": {
                      "tls_version": "TLS12",
                      "message_type": "server_key_exchange",
                      "mutation_operation": "setM",
                      "mutation_value": "ecdsa_sha224",
                      "target_role": "Client",
                      "receive_rule": "processServerKeyExchangeV2"
                    },
                    "branches": [{
                      "id": "accept-ske",
                      "acceptance": {
                        "behavior_id": "acceptInvalidMsg",
                        "phase": "after_first_deviation",
                        "conditions": "ruleLabel = processServerKeyExchangeV2 and node = client",
                        "modifications": "noCheck(6)"
                      }
                    }]
                  }]
                }
                """);
        Path request = temporary.resolve("request.json");
        Files.writeString(request, requestJson(input, registry, "[]"));
        Path output = temporary.resolve("output");
        Path manifestPath = new FollowupDslGenerator().generate(request, output);
        JsonNode root = new ObjectMapper().readTree(manifestPath.toFile());
        if (root.path("branch_count").asInt() != 1) {
            throw new AssertionError("Expected one mapping alternative: " + root);
        }
        Path branch = output.resolve("branch-accept-ske");
        JsonNode branchManifest = new ObjectMapper().readTree(
                branch.resolve("branch-manifest.json").toFile());
        if (branchManifest.path("additional_deviation_count").asInt() != 1
                || !branchManifest.path("source").path("run_id").asText().equals("source-run")
                || !branchManifest.path("source").path("case_id").asText().equals("source-case")) {
            throw new AssertionError("Incomplete follow-up provenance: " + branchManifest);
        }
        for (String name : new String[] {"tlsprofile.dsl", "deviation.dsl", "scenario.dsl"}) {
            if (!sha256(branch.resolve(name)).equals(
                    branchManifest.path("output_hashes").path(name).asText())) {
                throw new AssertionError("Output hash mismatch: " + name);
            }
        }
        if (!sha256(input.resolve("tlsprofile.dsl")).equals(
                sha256(branch.resolve("tlsprofile.dsl")))) {
            throw new AssertionError("Source profile changed");
        }
        var behaviors = new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                branch.resolve("deviation.dsl")).getBehaviorSpecs();
        if (behaviors.size() != 2
                || !"changeMessageFieldValues".equals(behaviors.get(0).getBehaviorId())
                || !"acceptInvalidMsg".equals(behaviors.get(1).getBehaviorId())) {
            throw new AssertionError("Original-first behavior order was lost");
        }
        String scenario = Files.readString(branch.resolve("scenario.dsl"));
        new ScenarioSpecLoader().loadScenarioSpec(branch.resolve("scenario.dsl")).validate();
        String property = scenario.substring(scenario.indexOf("ScenarioProperty"));
        if (!property.contains("followupInitialDeviation")
                || !property.contains("followupAcceptance")
                || !property.contains("handshakeDone")
                || property.contains("targetError")) {
            throw new AssertionError("Follow-up kept the error goal: " + scenario);
        }

        ObjectMapper json = new ObjectMapper();
        ObjectNode alternatives = (ObjectNode) json.readTree(registry.toFile());
        ArrayNode branches = (ArrayNode) alternatives.path("mappings").get(0).path("branches");
        ObjectNode second = branches.get(0).deepCopy();
        second.put("id", "another-acceptance");
        ((ObjectNode) second.path("acceptance")).put("behavior_id", "acceptAnotherWay");
        branches.add(second);
        json.writeValue(registry.toFile(), alternatives);
        Path alternativeOutput = temporary.resolve("alternatives");
        JsonNode alternativeManifest = json.readTree(new FollowupDslGenerator()
                .generate(request, alternativeOutput).toFile());
        if (alternativeManifest.path("branch_count").asInt() != 2
                || !Files.isDirectory(alternativeOutput.resolve("branch-another-acceptance"))) {
            throw new AssertionError("Mapping alternatives were not independently generated");
        }

        ((ObjectNode) alternatives.path("mappings").get(0).path("key"))
                .put("mutation_value", "wrong_value");
        json.writeValue(registry.toFile(), alternatives);
        Files.writeString(request, requestJson(input, registry, "[]"));
        expectFailure(request, temporary.resolve("bad-value"), "mutation value differs");
        Files.writeString(request, requestJson(input, registry,
                "[{\"id\":\"later\",\"parameters\":{}}]"));
        expectFailure(request, temporary.resolve("unsupported-extra"),
                "extra_templates are not supported");

        supportsAddedExtension(temporary);
        supportsRemovedExtension(temporary);
    }

    private static void supportsAddedExtension(Path temporary) throws Exception {
        Path input = Files.createDirectory(temporary.resolve("extension-inputs"));
        Files.copy(Path.of("tests/fixtures/papers/proinspector/table1-3/tlsprofile.dsl"),
                input.resolve("tlsprofile.dsl"));
        Files.writeString(input.resolve("deviation.dsl"), """
                BehaviorDeviationSpecification:
                  - BehaviorId: addUnexpectedExtension
                    Conditions: event = send and ruleMsgType = client_hello and node = client
                    Modifications: add(keyShares, keyShare(secp256r1, client, 6804))
                """);
        Files.copy(Path.of("tests/fixtures/initial/p1-p5/scenario.dsl"),
                input.resolve("scenario.dsl"));
        Path registry = temporary.resolve("extension-d5.json");
        Files.writeString(registry, """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "duplicate-key-share-v1",
                    "accepted_field": "keyShares",
                    "key": {
                      "tls_version": "TLS13",
                      "message_type": "client_hello",
                      "mutation_operation": "add",
                      "mutation_value": "keyShare(secp256r1, client, 6804)",
                      "target_role": "Server",
                      "receive_rule": "processClientHello"
                    },
                    "branches": [{
                      "id": "accept-duplicate-key-share",
                      "acceptance": {
                        "behavior_id": "acceptDuplicateKeyShare",
                        "phase": "after_first_deviation",
                        "conditions": "ruleLabel = processClientHello and node = server",
                        "modifications": "noCheck(3)"
                      }
                    }]
                  }]
                }
                """);
        Path request = temporary.resolve("extension-request.json");
        Files.writeString(request, requestJson(input, registry, "[]")
                .replace("serverKeyExchangeAlgorithm", "keyShares")
                .replace("ske-pair-v1", "duplicate-key-share-v1"));
        Path output = temporary.resolve("extension-output");
        new FollowupDslGenerator().generate(request, output);
        var behaviors = new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                output.resolve("branch-accept-duplicate-key-share/deviation.dsl"))
                .getBehaviorSpecs();
        if (behaviors.size() != 2
                || !"addUnexpectedExtension".equals(behaviors.get(0).getBehaviorId())
                || !(behaviors.get(0).getModificationSpecs().get(0)
                     instanceof BehaviorModificationSpec.AddMessage add)
                || !"keyShares".equals(add.field().source())
                || !"keyShare(secp256r1, client, 6804)".equals(add.value().source())) {
            throw new AssertionError("P1 extension mutation was not preserved");
        }
        ObjectMapper json = new ObjectMapper();
        ObjectNode withContinuation = (ObjectNode) json.readTree(registry.toFile());
        ((ObjectNode) withContinuation.path("mappings").get(0).path("branches").get(0))
                .set("continuations", json.readTree("""
                        [{
                          "behavior_id": "acceptTesterServerKeyExchange",
                          "phase": "after_target_acceptance",
                          "conditions": "ruleLabel = processServerKeyExchangeV2 and node = client",
                          "modifications": "noCheck(6)"
                        }]
                        """));
        json.writeValue(registry.toFile(), withContinuation);
        Path continued = temporary.resolve("extension-continued-output");
        new FollowupDslGenerator().generate(request, continued);
        Path continuedBranch = continued.resolve("branch-accept-duplicate-key-share");
        var continuedBehaviors = new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                continuedBranch.resolve("deviation.dsl")).getBehaviorSpecs();
        JsonNode continuedManifest = json.readTree(continuedBranch.resolve("branch-manifest.json").toFile());
        String continuedScenario = Files.readString(continuedBranch.resolve("scenario.dsl"));
        if (continuedBehaviors.size() != 3
                || !"acceptTesterServerKeyExchange".equals(continuedBehaviors.get(2).getBehaviorId())
                || continuedManifest.path("additional_deviation_count").asInt() != 2
                || !continuedScenario.contains("followupContinuation1")
                || continuedScenario.indexOf("followupAcceptance ;")
                   >= continuedScenario.indexOf("followupContinuation1 ;")) {
            throw new AssertionError("Ordered follow-up continuation was not preserved");
        }
        Files.writeString(request, Files.readString(request)
                .replace("\"max_additional_deviations\": 5", "\"max_additional_deviations\": 1"));
        expectFailure(request, temporary.resolve("extension-over-budget"),
                "exceeds additional deviation limit");
        Files.writeString(request, requestJson(input, registry, "[]")
                .replace("serverKeyExchangeAlgorithm", "keyShares")
                .replace("ske-pair-v1", "duplicate-key-share-v1"));
        ObjectNode wrong = (ObjectNode) json.readTree(registry.toFile());
        ((ObjectNode) wrong.path("mappings").get(0).path("key"))
                .put("mutation_operation", "setM");
        json.writeValue(registry.toFile(), wrong);
        expectFailure(request, temporary.resolve("extension-bad-operation"),
                "mutation operation");
    }

    private static void supportsRemovedExtension(Path temporary) throws Exception {
        Path input = Files.createDirectory(temporary.resolve("removed-extension-inputs"));
        Files.copy(Path.of("tests/fixtures/papers/proinspector/table1-3/tlsprofile.dsl"),
                input.resolve("tlsprofile.dsl"));
        Files.writeString(input.resolve("deviation.dsl"), """
                BehaviorDeviationSpecification:
                  - BehaviorId: removeNecessaryExtension
                    Conditions: event = send and ruleMsgType = client_hello and node = client
                    Modifications: remove(keyShares)
                """);
        Files.copy(Path.of("tests/fixtures/initial/p1-p5/scenario.dsl"),
                input.resolve("scenario.dsl"));
        Path registry = temporary.resolve("removed-extension-d5.json");
        Files.writeString(registry, """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "missing-key-share-v1",
                    "accepted_field": "keyShares",
                    "key": {
                      "tls_version": "TLS13",
                      "message_type": "client_hello",
                      "mutation_operation": "remove",
                      "target_role": "Server",
                      "receive_rule": "processClientHello"
                    },
                    "branches": [{
                      "id": "accept-missing-key-share",
                      "acceptance": {
                        "behavior_id": "acceptMissingKeyShare",
                        "phase": "after_first_deviation",
                        "conditions": "ruleLabel = processClientHello and node = server",
                        "modifications": "noCheck(8)"
                      }
                    }]
                  }]
                }
                """);
        Path request = temporary.resolve("removed-extension-request.json");
        Files.writeString(request, requestJson(input, registry, "[]")
                .replace("serverKeyExchangeAlgorithm", "keyShares")
                .replace("ske-pair-v1", "missing-key-share-v1"));
        Path output = temporary.resolve("removed-extension-output");
        new FollowupDslGenerator().generate(request, output);
        var behaviors = new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                output.resolve("branch-accept-missing-key-share/deviation.dsl"))
                .getBehaviorSpecs();
        if (behaviors.size() != 2
                || !"removeNecessaryExtension".equals(behaviors.get(0).getBehaviorId())
                || !(behaviors.get(0).getModificationSpecs().get(0)
                     instanceof BehaviorModificationSpec.RemoveMessage remove)
                || !"keyShares".equals(remove.field().source())) {
            throw new AssertionError("P2 extension removal was not preserved");
        }
        ObjectMapper json = new ObjectMapper();
        ObjectNode wrong = (ObjectNode) json.readTree(registry.toFile());
        ((ObjectNode) wrong.path("mappings").get(0).path("key"))
                .put("mutation_value", "bogus");
        json.writeValue(registry.toFile(), wrong);
        expectFailure(request, temporary.resolve("removed-extension-unexpected-value"),
                "must omit mutation_value");
    }

    private static String requestJson(Path input, Path registry, String extras) {
        return """
                {
                  "schema_version": 1,
                  "input_dir": "%s",
                  "run_id": "source-run",
                  "case_id": "source-case",
                  "profile_binding_id": "binding-1",
                  "acceptance_evidence_id": "manual-review-1",
                  "accepted_field": "serverKeyExchangeAlgorithm",
                  "mapping_registry": "%s",
                  "mapping_id": "ske-pair-v1",
                  "max_additional_deviations": 5,
                  "extra_templates": %s
                }
                """.formatted(input, registry, extras);
    }

    private static void expectFailure(Path request, Path output, String expected) throws Exception {
        try {
            new FollowupDslGenerator().generate(request, output);
            throw new AssertionError("Expected generator to reject " + expected);
        } catch (IllegalArgumentException failure) {
            if (!failure.getMessage().contains(expected)) {
                throw failure;
            }
        }
        if (Files.exists(output)) {
            throw new AssertionError("Failed generation published a branch");
        }
    }

    private static String sha256(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(Files.readAllBytes(path)));
    }
}
