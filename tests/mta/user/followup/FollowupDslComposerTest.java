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
        require(details.path("additional_deviation_count").asInt() == 0
                && details.path("target_model_alignment_count").asInt() == 1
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
        Files.writeString(request, requestJson(inputs, registry, -1));
        expectFailure(request, temporary.resolve("bad-budget"), "max_additional_deviations");
        Files.writeString(request, requestJson(inputs, registry, 6));
        expectFailure(request, temporary.resolve("excessive-budget"), "max_additional_deviations");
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

        checkZeroAdditionalContinuation(temporary, inputs);
        checkReviewedOriginalAmendment(temporary, inputs, template, request, registry);
        checkTargetOriginalAmendment(temporary);
        checkSeparateTesterAndTargetAccounting(temporary);
    }

    private static void checkSeparateTesterAndTargetAccounting(Path temporary) throws Exception {
        Path inputs = Files.createDirectory(temporary.resolve("cve-accounting-inputs"));
        Files.copy(Path.of("tests/fixtures/old/cve-2026-34873/tlsprofile.dsl"),
                inputs.resolve("tlsprofile.dsl"));
        Files.writeString(inputs.resolve("deviation.dsl"), """
                BehaviorDeviationSpecification:
                  - BehaviorId: removeNecessaryExtension
                    Conditions: event = send and ruleMsgType = client_hello and node = client
                    Modifications: remove(supportedVersions)
                """);
        Files.writeString(inputs.resolve("scenario.dsl"), """
                ActionProposition [removeNecessaryExtension]: ruleLabel = removeNecessaryExtension
                StateProposition [targetError]: server.state = error
                ScenarioProperty:
                  anyStep* ; removeNecessaryExtension ; anyStep* ; targetError
                """);
        Path template = temporary.resolve("cve-accounting-effect.dsl");
        Files.writeString(template, """
                ActionProposition [removeNecessaryExtension]: ruleLabel = removeNecessaryExtension
                ActionProposition [acceptInvalidMsg]: ruleLabel = acceptInvalidMsg
                ActionProposition [injectCcs]: ruleLabel = injectCcs
                ActionProposition [injectFinished]: ruleLabel = injectFinished
                StateProposition [targetDone]: server.state = done
                ScenarioProperty:
                  anyStep* ; removeNecessaryExtension ; anyStep* ; acceptInvalidMsg ;
                  anyStep* ; injectCcs ; anyStep* ; injectFinished ; anyStep* ; targetDone
                """);
        Path registry = temporary.resolve("cve-accounting-mapping.json");
        String registryText = """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "cve-counting-v1",
                    "source": {
                      "initial_behavior_ids": ["removeNecessaryExtension"],
                      "initial_deviation_sha256": "%s",
                      "initial_scenario_sha256": "%s"
                    },
                    "branches": [{
                      "id": "cve-path",
                      "original_amendments": [{
                        "behavior_id": "removeNecessaryExtension",
                        "expected_conditions": "event = send and ruleMsgType = client_hello and node = client",
                        "expected_modifications": "remove(supportedVersions)",
                        "replacement_conditions": "ruleLabel = buildSecondClientHelloV3 and node = client and nthHandshake = 2",
                        "reviewed_parent_occurrence_action_index": 104
                      }],
                      "ordered_blocks": [
                        {
                          "behavior_id": "acceptInvalidMsg",
                          "conditions": "ruleLabel = processClientHello and node = server",
                          "modifications": "noCheck(8) and noCheck(21) and setF(masterSecret, zeroNonce)",
                          "accounting": "target_model_alignment",
                          "placement": {"after": "removeNecessaryExtension"}
                        },
                        {
                          "behavior_id": "injectCcs",
                          "conditions": "ruleLabel = injectClient and node = client",
                          "modifications": "inject(tls-12-change-cipher-spec)",
                          "accounting": "tester_deviation",
                          "placement": {"after": "acceptInvalidMsg"}
                        },
                        {
                          "behavior_id": "injectFinished",
                          "conditions": "ruleLabel = injectClient and node = client",
                          "modifications": "inject(tls-12-finished)",
                          "accounting": "tester_deviation",
                          "placement": {"after": "injectCcs"}
                        }
                      ],
                      "scenario_template": {"path": "cve-accounting-effect.dsl", "sha256": "%s"}
                    }]
                  }]
                }
                """.formatted(sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template));
        Files.writeString(registry, registryText);
        Path request = temporary.resolve("cve-accounting-request.json");
        Files.writeString(request, requestJson(inputs, registry, 2)
                .replace("pha-v1", "cve-counting-v1"));
        Path output = temporary.resolve("cve-accounting-output");
        new FollowupDslComposer().compose(request, output);
        JsonNode manifest = new ObjectMapper().readTree(output.resolve(
                "branch-cve-path/branch-manifest.json").toFile());
        require(manifest.path("additional_deviation_count").asInt() == 2
                        && manifest.path("target_model_alignment_count").asInt() == 1
                        && manifest.path("additional_behavior_block_count").asInt() == 3
                        && manifest.path("source").path("selected_parent_wire_action_index").asInt() == 104
                        && manifest.path("mapping").path("original_amendments").get(0)
                                .path("append_modifications").asText().isEmpty(),
                "Two tester sends and one target alignment must remain separate counts");
        String cumulative = Files.readString(output.resolve("branch-cve-path/deviation.dsl"));
        require(cumulative.contains("Conditions: ruleLabel = buildSecondClientHelloV3 and node = client and nthHandshake = 2")
                        && cumulative.contains("Modifications: remove(supportedVersions)"),
                "Reviewed CH2 occurrence must keep the original P2 mutation");

        Files.writeString(request, requestJson(inputs, registry, 0)
                .replace("pha-v1", "cve-counting-v1"));
        expectFailure(request, temporary.resolve("cve-zero-tester-budget"),
                "Branch exceeds max_additional_deviations tester message blocks");
        Files.writeString(request, requestJson(inputs, registry, 2)
                .replace("pha-v1", "cve-counting-v1"));

        Files.writeString(registry, registryText.replace(
                "\"replacement_conditions\": \"ruleLabel = buildSecondClientHelloV3 and node = client and nthHandshake = 2\"",
                "\"replacement_conditions\": \"event = send and ruleMsgType = client_hello and node = client\""));
        expectFailure(request, temporary.resolve("cve-no-op-amendment"),
                "Original amendment must change conditions or append modifications");
        Files.writeString(registry, registryText);

        String p2Tester = registryText.replaceFirst(
                "ruleLabel = injectClient and node = client",
                "ruleLabel = buildSecondClientHelloV3 and node = client")
                .replace("inject(tls-12-change-cipher-spec)", "remove(supportedVersions)");
        Files.writeString(registry, p2Tester);
        Path p2Output = temporary.resolve("cve-p2-tester-accounting");
        new FollowupDslComposer().compose(request, p2Output);
        JsonNode p2Manifest = new ObjectMapper().readTree(p2Output.resolve(
                "branch-cve-path/branch-manifest.json").toFile());
        require(p2Manifest.path("additional_deviation_count").asInt() == 2,
                "A tester-sent P2 block must count once alongside P5");

        Files.writeString(registry, registryText.replace(
                "\"accounting\": \"tester_deviation\",", ""));
        expectFailure(request, temporary.resolve("cve-missing-accounting"),
                "accounting must be nonblank text");

        Files.writeString(registry, registryText.replace(
                "\"modifications\": \"inject(tls-12-finished)\"",
                "\"modifications\": \"noCheck(8)\""));
        expectFailure(request, temporary.resolve("cve-tester-nocheck"),
                "tester_deviation must be a tester-sent P1-P5 operation");

        Files.writeString(registry, registryText.replace(
                "\"accounting\": \"target_model_alignment\"",
                "\"accounting\": \"tester_deviation\""));
        expectFailure(request, temporary.resolve("cve-target-miscount"),
                "tester_deviation must be a tester-sent P1-P5 operation");

        Files.writeString(registry, registryText.replace(
                "ruleLabel = injectClient and node = client",
                "ruleLabel = injectServer and node = server"));
        expectFailure(request, temporary.resolve("cve-wrong-tester"),
                "tester_deviation must be a tester-sent P1-P5 operation");

        Files.writeString(registry, registryText.replace(
                "ruleLabel = processClientHello and node = server",
                "ruleLabel = processClientHello and node = client"));
        expectFailure(request, temporary.resolve("cve-bad-target-accounting"),
                "target_model_alignment must be target-side");
    }

    private static void checkZeroAdditionalContinuation(Path temporary, Path inputs)
            throws Exception {
        Path template = temporary.resolve("zero-additional-effect.dsl");
        Files.writeString(template, """
                ActionProposition [skipCertificate]: ruleLabel = skipCertificate
                ActionProposition [skipCertificateVerify]: ruleLabel = skipCertificateVerify
                StateProposition [handshakeDone]: server.state = done and client.state = done
                ScenarioProperty:
                  anyStep* ; skipCertificate ; anyStep* ; skipCertificateVerify ;
                  anyStep* ; handshakeDone
                """);
        Path registry = temporary.resolve("zero-additional-mapping.json");
        Files.writeString(registry, """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "pha-v1",
                    "source": {
                      "initial_behavior_ids": ["skipCertificate", "skipCertificateVerify"],
                      "initial_deviation_sha256": "%s",
                      "initial_scenario_sha256": "%s"
                    },
                    "branches": [{
                      "id": "normal-continuation",
                      "ordered_blocks": [],
                      "scenario_template": {
                        "path": "zero-additional-effect.dsl", "sha256": "%s"
                      }
                    }]
                  }]
                }
                """.formatted(sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template)));
        Path request = temporary.resolve("zero-additional-request.json");
        Files.writeString(request, requestJson(inputs, registry, 0));
        Path output = temporary.resolve("zero-additional-output");
        new FollowupDslComposer().compose(request, output);
        Path branch = output.resolve("branch-normal-continuation");
        JsonNode manifest = new ObjectMapper().readTree(
                branch.resolve("branch-manifest.json").toFile());
        require(manifest.path("additional_deviation_count").asInt(-1) == 0
                        && manifest.path("target_model_alignment_count").asInt(-1) == 0
                        && manifest.path("additional_behavior_block_count").asInt(-1) == 0
                        && manifest.path("max_additional_deviations").asInt(-1) == 0
                        && manifest.path("mapping").path("ordered_insertions").isEmpty()
                        && manifest.path("mapping").path("original_amendments").isEmpty(),
                "N=0 continuation must preserve empty block and amendment counts");
        require(new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                        branch.resolve("deviation.dsl")).getBehaviorSpecs()
                        .equals(new BehaviorSpecLoader().loadBehaviorDeviationSpecification(
                                inputs.resolve("deviation.dsl")).getBehaviorSpecs()),
                "N=0 continuation changed the original deviation DSL behaviors");
        require(sha256(branch.resolve("tlsprofile.dsl")).equals(
                        sha256(inputs.resolve("tlsprofile.dsl")))
                        && new ScenarioSpecLoader().loadScenarioSpec(
                                branch.resolve("scenario.dsl")).equals(
                                new ScenarioSpecLoader().loadScenarioSpec(template))
                        && sha256(branch.resolve("scenario.dsl")).equals(
                                manifest.path("output_hashes").path("scenario.dsl").asText()),
                "N=0 continuation must keep the profile and use the reviewed goal");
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
        expectFailure(request, temporary.resolve("tester-original-setf"),
                "Original amendment noCheck/setF requires an explicit target node");

        writeAmendmentRegistry(registry, inputs, template,
                originalAmendment.replace("setF(clientState, V3C-CT-HLO)", "noCheck(8)"));
        expectFailure(request, temporary.resolve("tester-original-nocheck"),
                "Original amendment noCheck/setF requires an explicit target node");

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

    private static void checkTargetOriginalAmendment(Path temporary) throws Exception {
        Path inputs = Files.createDirectory(temporary.resolve("target-amendment-inputs"));
        Files.copy(Path.of("tests/fixtures/old/cve-2026-34873/tlsprofile.dsl"),
                inputs.resolve("tlsprofile.dsl"));
        Files.writeString(inputs.resolve("deviation.dsl"), """
                BehaviorDeviationSpecification:
                  - BehaviorId: targetAccept
                    Conditions: ruleLabel = processClientHello and node = server
                    Modifications: noCheck(8)
                """);
        Files.writeString(inputs.resolve("scenario.dsl"), """
                ActionProposition [targetAccept]: ruleLabel = targetAccept
                StateProposition [targetError]: server.state = error
                ScenarioProperty:
                  anyStep* ; targetAccept ; anyStep* ; targetError
                """);
        Path template = temporary.resolve("target-amendment-effect.dsl");
        Files.writeString(template, """
                ActionProposition [targetAccept]: ruleLabel = targetAccept
                ActionProposition [targetAdvance]: ruleLabel = targetAdvance
                StateProposition [targetDone]: server.state = done
                ScenarioProperty:
                  anyStep* ; targetAccept ; anyStep* ; targetAdvance ; anyStep* ; targetDone
                """);
        Path registry = temporary.resolve("target-amendment-mapping.json");
        String registryText = """
                {
                  "schema_version": 1,
                  "mappings": [{
                    "id": "pha-v1",
                    "source": {
                      "initial_behavior_ids": ["targetAccept"],
                      "initial_deviation_sha256": "%s",
                      "initial_scenario_sha256": "%s"
                    },
                    "branches": [{
                      "id": "target-continuation",
                      "original_amendments": [{
                        "behavior_id": "targetAccept",
                        "expected_conditions": "ruleLabel = processClientHello and node = server",
                        "expected_modifications": "noCheck(8)",
                        "replacement_conditions": "ruleLabel = processClientHello and node = server and resumedSession = true",
                        "append_modifications": "setF(masterSecret, zeroNonce)",
                        "reviewed_parent_occurrence_action_index": 20
                      }],
                      "ordered_blocks": [{
                        "behavior_id": "targetAdvance",
                        "conditions": "ruleLabel = buildServerHelloV2 and node = server",
                        "modifications": "setF(serverState, V2S-CT-FIN)",
                        "accounting": "target_model_alignment",
                        "placement": {"after": "targetAccept"}
                      }],
                      "scenario_template": {
                        "path": "target-amendment-effect.dsl", "sha256": "%s"
                      }
                    }]
                  }]
                }
                """.formatted(sha256(inputs.resolve("deviation.dsl")),
                sha256(inputs.resolve("scenario.dsl")), sha256(template));
        Files.writeString(registry, registryText);
        Path request = temporary.resolve("target-amendment-request.json");
        Files.writeString(request, requestJson(inputs, registry, 2));
        Path output = temporary.resolve("target-amendment-output");
        new FollowupDslComposer().compose(request, output);
        Path branch = output.resolve("branch-target-continuation");
        JsonNode manifest = new ObjectMapper().readTree(
                branch.resolve("branch-manifest.json").toFile());
        require(manifest.path("amended_original_behavior_count").asInt() == 1
                        && manifest.path("target_model_alignment_count").asInt() == 1
                        && manifest.path("additional_deviation_count").asInt() == 0
                        && Files.readString(branch.resolve("deviation.dsl")).contains(
                                "Modifications: noCheck(8) and setF(masterSecret, zeroNonce)"),
                "Target-side original amendment or accounting was lost");

        Files.writeString(registry, registryText.replace(
                "node = server and resumedSession = true",
                "resumedSession = true"));
        expectFailure(request, temporary.resolve("ambiguous-original-amendment"),
                "Original amendment noCheck/setF requires an explicit target node");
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
                        "accounting": "target_model_alignment",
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
                        "accounting": "target_model_alignment",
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
