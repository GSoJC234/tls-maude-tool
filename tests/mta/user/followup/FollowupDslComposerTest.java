package mta.user.followup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.scenario.ScenarioSpecLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/** Checks ordered two-omission continuation without invoking Maude or a peer. */
public final class FollowupDslComposerTest {
    private FollowupDslComposerTest() { }

    public static void main(String[] args) throws Exception {
        Path temporary = Files.createTempDirectory("followup-compose-");
        Path inputs = Files.createDirectory(temporary.resolve("inputs"));
        Files.copy(Path.of("tests/fixtures/old/cve-2026-55962/tlsprofile.dsl"),
                inputs.resolve("tlsprofile.dsl"));
        Files.writeString(inputs.resolve("deviation.dsl"), """
                BehaviorDeviationSpecification:
                  - BehaviorId: skipCertificate
                    Conditions: ruleLabel = buildClientCertificateV3 and node = client
                    Modifications: skip()
                  - BehaviorId: skipCertificateVerify
                    Conditions: ruleLabel = buildClientCertificateVerifyV3 and node = client
                    Modifications: skip()
                """);
        Files.writeString(inputs.resolve("scenario.dsl"), """
                ActionProposition [skipCertificate]: ruleLabel = skipCertificate
                StateProposition [targetServerError]: server.state = error
                ScenarioProperty:
                  anyStep* ;
                  skipCertificate ;
                  anyStep* ;
                  targetServerError
                """);
        Path template = temporary.resolve("effect.dsl");
        Files.writeString(template, """
                ActionProposition [advanceState]: ruleLabel = advanceState
                ActionProposition [skipCertificate]: ruleLabel = skipCertificate
                ActionProposition [skipCertificateVerify]: ruleLabel = skipCertificateVerify
                StateProposition [handshakeDone]: server.state = done and client.state = done
                ScenarioProperty:
                  anyStep* ;
                  advanceState ;
                  skipCertificate ;
                  skipCertificateVerify ;
                  anyStep* ;
                  handshakeDone
                """);
        Path registry = temporary.resolve("mapping.json");
        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template),
                "[\"skipCertificate\",\"skipCertificateVerify\"]", "skipCertificate");
        Path request = temporary.resolve("request.json");
        Files.writeString(request, requestJson(inputs, registry, 5));

        Path output = temporary.resolve("composed");
        Path manifest = new FollowupDslComposer().compose(request, output);
        JsonNode root = new ObjectMapper().readTree(manifest.toFile());
        require(root.path("branch_count").asInt() == 1,
                "Expected one branch");
        Path branch = output.resolve("branch-advance-state");
        JsonNode details = new ObjectMapper().readTree(
                branch.resolve("branch-manifest.json").toFile());
        require(details.path("additional_deviation_count").asInt() == 1
                && details.path("source").path("case_id").asText().equals("source-case")
                && details.path("source").path("parent_case_fingerprint").asText()
                        .equals("a".repeat(64))
                && details.path("source").path("first_failure_evidence_id").asText()
                        .equals("reviewed-ledger-sha"),
                "Parent evidence was not linked");
        var behaviors = new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                branch.resolve("deviation.dsl")).getBehaviorSpecs();
        require(behaviors.stream().map(item -> item.getBehaviorId()).toList().equals(
                        List.of("advanceState", "skipCertificate", "skipCertificateVerify")),
                "Original omissions were not preserved after the inserted block");
        new ScenarioSpecLoader().loadScenarioSpec(branch.resolve("scenario.dsl")).validate();
        require(sha256(branch.resolve("scenario.dsl")).equals(
                        details.path("output_hashes").path("scenario.dsl").asText())
                && sha256(branch.resolve("deviation.dsl")).equals(
                        details.path("output_hashes").path("deviation.dsl").asText())
                && sha256(template).equals(details.path("mapping")
                        .path("scenario_template_sha256").asText()),
                "Output or template hash mismatch");
        require(sha256(inputs.resolve("deviation.dsl")).equals(
                        details.path("source").path("input_hashes")
                                .path("deviation.dsl").asText()),
                "Parent deviation hash not recorded");
        Path repeated = temporary.resolve("composed-repeat");
        Path repeatedManifest = new FollowupDslComposer().compose(request, repeated);
        require(sha256(manifest).equals(sha256(repeatedManifest))
                        && sha256(branch.resolve("branch-manifest.json")).equals(sha256(
                                repeated.resolve("branch-advance-state/branch-manifest.json"))),
                "Identical composition inputs changed the manifest bytes");

        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template),
                "[\"skipCertificateVerify\",\"skipCertificate\"]", "skipCertificate");
        expectFailure(request, temporary.resolve("bad-order"), "initial_behavior_ids differ");
        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template),
                "[\"skipCertificate\",\"skipCertificateVerify\"]", "missingAnchor");
        expectFailure(request, temporary.resolve("bad-anchor"), "Unknown placement anchor");
        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), "0".repeat(64),
                "[\"skipCertificate\",\"skipCertificateVerify\"]", "skipCertificate");
        expectFailure(request, temporary.resolve("bad-template"), "Scenario template SHA-256 differs");
        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template),
                "[\"skipCertificate\",\"skipCertificateVerify\"]", "skipCertificate");
        Files.writeString(request, requestJson(inputs, registry, 0));
        expectFailure(request, temporary.resolve("bad-budget"), "max_additional_deviations");
        Files.writeString(request, requestJson(inputs, registry, 5));

        String validTemplate = Files.readString(template);
        String wrongOrder = validTemplate.replace("advanceState ;\n  skipCertificate ;",
                "skipCertificate ;\n  advanceState ;");
        require(!wrongOrder.equals(validTemplate), "Test did not reorder behavior references");
        Files.writeString(template, wrongOrder);
        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template),
                "[\"skipCertificate\",\"skipCertificateVerify\"]", "skipCertificate");
        expectFailure(request, temporary.resolve("bad-scenario-order"),
                "ScenarioProperty must execute all cumulative BehaviorIds");

        String missingOriginal = validTemplate.replace("  skipCertificateVerify ;\n", "");
        require(!missingOriginal.equals(validTemplate), "Test did not omit behavior reference");
        Files.writeString(template, missingOriginal);
        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template),
                "[\"skipCertificate\",\"skipCertificateVerify\"]", "skipCertificate");
        expectFailure(request, temporary.resolve("missing-original-reference"),
                "ScenarioProperty must execute all cumulative BehaviorIds");

        Files.writeString(template, validTemplate);
        writeRegistry(registry, sha256(inputs.resolve("deviation.dsl")),
                "0".repeat(64), sha256(template),
                "[\"skipCertificate\",\"skipCertificateVerify\"]", "skipCertificate");
        expectFailure(request, temporary.resolve("wrong-parent-scenario"),
                "initial_scenario_sha256 differs");

        checkReviewedOriginalAmendment(temporary, inputs, template, request, registry);
    }

    private static void checkReviewedOriginalAmendment(Path temporary, Path inputs,
                                                       Path template, Path request,
                                                       Path registry) throws Exception {
        String originalAmendment = """
                "original_amendments": [{
                  "behavior_id": "skipCertificate",
                  "expected_conditions": "ruleLabel = buildClientCertificateV3 and node = client",
                  "expected_modifications": "skip",
                  "replacement_conditions": "ruleLabel = buildClientCertificateV3 and node = client and event = send",
                  "append_modifications": "setF(clientState, V3C-CT-HLO)",
                  "reviewed_parent_occurrence_action_index": 30
                }],
                """;
        writeAmendmentRegistry(registry, inputs, template, originalAmendment);
        Path amendedOutput = temporary.resolve("amended-original");
        new FollowupDslComposer().compose(request, amendedOutput);
        Path branch = amendedOutput.resolve("branch-advance-state");
        JsonNode details = new ObjectMapper().readTree(
                branch.resolve("branch-manifest.json").toFile());
        var behaviors = new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                branch.resolve("deviation.dsl")).getBehaviorSpecs();
        var amended = behaviors.get(1);
        require(behaviors.stream().map(item -> item.getBehaviorId()).toList().equals(
                        List.of("advanceState", "skipCertificate", "skipCertificateVerify"))
                        && amended.getModificationSpecs().size() == 2
                        && amended.getModificationSpecs().get(0).equals(
                                new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                                        inputs.resolve("deviation.dsl"))
                                        .getBehaviorSpecs().get(0).getModificationSpecs().get(0)),
                "Original mutation was lost or reordered by amendment");
        require(Files.readString(branch.resolve("deviation.dsl")).contains(
                        "Modifications: skip and setF(clientState, V3C-CT-HLO)"),
                "Appended state update is absent from cumulative DSL");
        JsonNode audit = details.path("mapping").path("original_amendments").get(0);
        require(details.path("amended_original_behavior_count").asInt() == 1
                        && details.path("additional_deviation_count").asInt() == 1
                        && details.path("source").path("selected_parent_wire_action_index").asInt() == 30
                        && audit.path("original_conditions").asText().equals(
                                "ruleLabel = buildClientCertificateV3 and node = client")
                        && audit.path("replacement_conditions").asText().equals(
                                "ruleLabel = buildClientCertificateV3 and node = client and event = send")
                        && audit.path("original_modifications").asText().equals("skip")
                        && audit.path("append_modifications").asText().equals(
                                "setF(clientState, V3C-CT-HLO)"),
                "Original amendment audit or selected occurrence was not recorded");

        writeAmendmentRegistry(registry, inputs, template,
                originalAmendment.replace("\"expected_modifications\": \"skip\"",
                        "\"expected_modifications\": \"remove(supportedVersions)\""));
        expectFailure(request, temporary.resolve("bad-original-modification"),
                "expected_modifications differ");
        writeAmendmentRegistry(registry, inputs, template,
                originalAmendment.replace("\"reviewed_parent_occurrence_action_index\": 30",
                        "\"reviewed_parent_occurrence_action_index\": -1"));
        expectFailure(request, temporary.resolve("bad-reviewed-occurrence"),
                "requires reviewed_parent_occurrence_action_index");
    }

    private static void writeAmendmentRegistry(Path path, Path inputs, Path template,
                                                String originalAmendment) throws Exception {
        Files.writeString(path, """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "pha-v1",
                    "source": {
                      "initial_behavior_ids": ["skipCertificate","skipCertificateVerify"],
                      "initial_deviation_sha256": "%s",
                      "initial_scenario_sha256": "%s"
                    },
                    "branches": [{
                      "id": "advance-state",
                      %s
                      "ordered_blocks": [{
                        "behavior_id": "advanceState",
                        "conditions": "ruleLabel = buildPostClientAuthenticationV3 and node = server",
                        "modifications": "setF(serverState, V3S-CT-CERT-VF)",
                        "placement": {"before": "skipCertificate"}
                      }],
                      "scenario_template": {"path": "effect.dsl", "sha256": "%s"}
                    }]
                  }]
                }
                """.formatted(sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), originalAmendment,
                sha256(template)));
    }

    private static void writeRegistry(Path path, String originalHash, String originalScenarioHash,
                                      String templateHash,
                                      String originalIds, String anchor) throws Exception {
        Files.writeString(path, """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "pha-v1",
                    "source": {
                      "initial_behavior_ids": %s,
                      "initial_deviation_sha256": "%s",
                      "initial_scenario_sha256": "%s"
                    },
                    "branches": [{
                      "id": "advance-state",
                      "ordered_blocks": [{
                        "behavior_id": "advanceState",
                        "conditions": "ruleLabel = buildPostClientAuthenticationV3 and node = server",
                        "modifications": "setF(serverState, V3S-CT-CERT-VF)",
                        "placement": {"before": "%s"}
                      }],
                      "scenario_template": {"path": "effect.dsl", "sha256": "%s"}
                    }]
                  }]
                }
                """.formatted(originalIds, originalHash, originalScenarioHash,
                        anchor, templateHash));
    }

    private static String requestJson(Path input, Path registry, int budget) {
        return """
                {
                  "schema_version": 1,
                  "input_dir": "%s",
                  "mapping_registry": "%s",
                  "mapping_id": "pha-v1",
                  "run_id": "source-run",
                  "case_id": "source-case",
                  "parent_case_fingerprint": "%s",
                  "profile_binding_id": "invocation-000000",
                  "first_failure_evidence_id": "reviewed-ledger-sha",
                  "max_additional_deviations": %d
                }
                """.formatted(input, registry, "a".repeat(64), budget);
    }

    private static void expectFailure(Path request, Path output, String fragment) throws Exception {
        try {
            new FollowupDslComposer().compose(request, output);
            throw new AssertionError("Expected failure: " + fragment);
        } catch (IllegalArgumentException expected) {
            require(expected.getMessage().contains(fragment),
                    "Unexpected rejection: " + expected.getMessage());
        }
        require(!Files.exists(output), "Failed composition published a branch");
    }

    private static String sha256(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(Files.readAllBytes(path)));
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
