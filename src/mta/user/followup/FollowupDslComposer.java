package mta.user.followup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorSpec;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.behavior.BehaviorModificationSpec;
import mta.user.common.ActionExpression;
import mta.user.common.ScenarioExpression;
import mta.user.common.StepExpression;
import mta.user.exploitability.BehaviorDslRenderer;
import mta.user.exploitability.ScenarioDslRenderer;
import mta.user.profile.TLSProfileLoader;
import mta.user.scenario.ScenarioSpec;
import mta.user.scenario.ScenarioSpecLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Composes reviewed, ordered follow-up DSL from a verified parent test input.
 * This only validates and records inputs; it never infers an RFC requirement,
 * judges a target result, or edits a generated Scen/Java test.
 */
public final class FollowupDslComposer {
    private static final int SCHEMA_VERSION = 1;
    private static final String PROFILE = "tlsprofile.dsl";
    private static final String DEVIATION = "deviation.dsl";
    private static final String SCENARIO = "scenario.dsl";
    private static final List<String> VALUE_DOMAINS = List.of("valuedomain.dsl", "valuedomains.dsl");

    private final ObjectMapper json = new ObjectMapper();
    private final BehaviorSpecLoader behaviorLoader = new BehaviorSpecLoader();
    private final ScenarioSpecLoader scenarioLoader = new ScenarioSpecLoader();
    private final BehaviorDslRenderer behaviorRenderer = new BehaviorDslRenderer();
    private final ScenarioDslRenderer scenarioRenderer = new ScenarioDslRenderer();

    public Path compose(Path requestPath, Path outputDirectory) throws IOException {
        JsonNode request = readObject(requestPath, "follow-up request");
        require(request.path("schema_version").asInt(-1) == SCHEMA_VERSION,
                "Request schema_version must be 1");
        String runId = identifier(request, "run_id");
        String caseId = identifier(request, "case_id");
        String bindingId = identifier(request, "profile_binding_id");
        String parentFingerprint = digestText(request, "parent_case_fingerprint");
        String failureEvidenceId = text(request, "first_failure_evidence_id");
        String mappingId = identifier(request, "mapping_id");
        int maxAdditional = request.path("max_additional_deviations").asInt(-1);
        require(maxAdditional >= 0 && maxAdditional <= 5,
                "max_additional_deviations must be between 0 and 5");

        Path inputDirectory = Path.of(text(request, "input_dir")).toAbsolutePath().normalize();
        Path registryPath = file(Path.of(text(request, "mapping_registry")));
        Path profilePath = file(inputDirectory.resolve(PROFILE));
        Path deviationPath = file(inputDirectory.resolve(DEVIATION));
        Path scenarioPath = file(inputDirectory.resolve(SCENARIO));
        var targetProfile = new TLSProfileLoader().loadTLSProfiles(profilePath).getTarget();
        require(targetProfile != null && targetProfile.getTlsRole() != null,
                "Parent profile requires a target TLS role");
        String targetNode = targetProfile.getTlsRole().name().toLowerCase(Locale.ROOT);
        require(targetNode.equals("client") || targetNode.equals("server"),
                "Parent target must be a client or server endpoint");
        String testerNode = targetNode.equals("server") ? "client" : "server";
        List<Path> sourcePaths = new ArrayList<>(List.of(profilePath, deviationPath, scenarioPath));
        for (String name : VALUE_DOMAINS) {
            Path candidate = inputDirectory.resolve(name);
            if (Files.exists(candidate)) {
                sourcePaths.add(file(candidate));
            }
        }
        require(sourcePaths.size() <= 4, "Only one value-domain DSL is allowed");
        BehaviorDeviationSpecification original = behaviorLoader
                .loadBehaviorDeviationSpecification(deviationPath);
        require(!original.getBehaviorSpecs().isEmpty(), "Parent deviation DSL has no BehaviorId");
        uniqueIds(original.getBehaviorSpecs());
        ScenarioSpec originalScenario = scenarioLoader.loadScenarioSpec(scenarioPath);
        originalScenario.validate();

        JsonNode registry = readObject(registryPath, "follow-up mapping registry");
        require(registry.path("schema_version").asInt(-1) == SCHEMA_VERSION,
                "Mapping registry schema_version must be 1");
        JsonNode mapping = findById(registry.path("mappings"), mappingId, "mapping");
        validateSource(mapping.path("source"), original, deviationPath, scenarioPath);
        JsonNode branches = mapping.path("branches");
        require(branches.isArray() && !branches.isEmpty(), "Mapping requires branches");

        Path destination = outputDirectory.toAbsolutePath().normalize();
        require(!Files.exists(destination), "Output directory already exists: " + destination);
        Path parent = destination.getParent();
        require(parent != null && Files.isDirectory(parent),
                "Output parent directory does not exist: " + parent);
        Path staging = Files.createDirectory(parent.resolve("." + destination.getFileName()
                + ".staging-" + UUID.randomUUID()));
        try {
            Map<String, String> sourceHashes = fileHashes(sourcePaths);
            List<Map<String, Object>> branchEntries = new ArrayList<>();
            Set<String> branchIds = new LinkedHashSet<>();
            for (JsonNode branch : branches) {
                String branchId = identifier(branch, "id");
                require(branchIds.add(branchId), "Duplicate branch id: " + branchId);
                List<BehaviorSpec> cumulative = new ArrayList<>(original.getBehaviorSpecs());
                List<Map<String, Object>> amendmentRecords = new ArrayList<>();
                Set<String> amendedIds = new LinkedHashSet<>();
                JsonNode amendments = branch.path("original_amendments");
                require(amendments.isMissingNode() || amendments.isArray(),
                        "original_amendments must be an array");
                for (JsonNode amendment : amendments) {
                    String behaviorId = identifier(amendment, "behavior_id");
                    require(amendedIds.add(behaviorId),
                            "Duplicate original amendment: " + behaviorId);
                    int index = indexOf(cumulative, behaviorId);
                    require(index >= 0, "Unknown original BehaviorId amendment: " + behaviorId);
                    int occurrence = amendment.path("reviewed_parent_occurrence_action_index").asInt(-1);
                    require(occurrence >= 0,
                            "Original amendment requires reviewed_parent_occurrence_action_index");
                    OriginalAmendment amended = amendOriginal(cumulative.get(index), amendment,
                            targetNode, testerNode);
                    cumulative.set(index, amended.behavior());
                    Map<String, Object> record = new LinkedHashMap<>();
                    record.put("behavior_id", behaviorId);
                    record.put("reviewed_parent_occurrence_action_index", occurrence);
                    record.put("original_conditions", amended.originalConditions());
                    record.put("replacement_conditions", amended.replacementConditions());
                    record.put("original_modifications", amended.originalModifications());
                    record.put("append_modifications", amended.appendModifications());
                    record.put("cumulative_modifications", amended.cumulativeModifications());
                    amendmentRecords.add(record);
                }
                JsonNode blocks = branch.path("ordered_blocks");
                require(blocks.isArray(), "ordered_blocks must be an array");
                List<Map<String, String>> placementRecords = new ArrayList<>();
                int testerDeviationCount = 0;
                int targetAlignmentCount = 0;
                for (JsonNode block : blocks) {
                    BehaviorSpec added = parseBlock(block);
                    // A target-side D5 block explains the model's acceptance of the
                    // observed input. It is not another message sent by the tester.
                    String accounting = text(block, "accounting");
                    require(accounting.equals("tester_deviation")
                                    || accounting.equals("target_model_alignment"),
                            "Block accounting must be tester_deviation or target_model_alignment");
                    if (accounting.equals("tester_deviation")) {
                        require(testerDeviation(added, testerNode, targetNode),
                                "tester_deviation must be a tester-sent P1-P5 operation without noCheck/setF");
                        testerDeviationCount++;
                    } else {
                        require(targetAlignment(added, targetNode),
                                "target_model_alignment must be target-side noCheck/setF only");
                        targetAlignmentCount++;
                    }
                    String anchor = placementAnchor(block.path("placement"));
                    boolean before = block.path("placement").has("before");
                    require(cumulative.stream().noneMatch(item -> item.getBehaviorId()
                            .equals(added.getBehaviorId())),
                            "Duplicate BehaviorId: " + added.getBehaviorId());
                    int index = indexOf(cumulative, anchor);
                    require(index >= 0, "Unknown placement anchor: " + anchor);
                    cumulative.add(before ? index : index + 1, added);
                    Map<String, String> placement = new LinkedHashMap<>();
                    placement.put("behavior_id", added.getBehaviorId());
                    placement.put("relative_to", anchor);
                    placement.put("position", before ? "before" : "after");
                    placement.put("accounting", accounting);
                    placementRecords.add(placement);
                }
                require(testerDeviationCount <= maxAdditional,
                        "Branch exceeds max_additional_deviations tester message blocks");
                BehaviorDeviationSpecification cumulativeSpec = new BehaviorDeviationSpecification();
                cumulative.forEach(cumulativeSpec::addBehaviorSpec);
                String deviationText = behaviorRenderer.render(cumulativeSpec);
                require(cumulative.equals(behaviorLoader
                                .loadBehaviorDeviationSpecificationFromString(deviationText)
                                .getBehaviorSpecs()),
                        "Cumulative deviation DSL failed round-trip validation");

                JsonNode template = branch.path("scenario_template");
                Path templatePath = relativeTemplate(registryPath, text(template, "path"));
                String templateHash = digestText(template, "sha256");
                require(sha256(templatePath).equals(templateHash),
                        "Scenario template SHA-256 differs from mapping registry");
                ScenarioSpec scenarioSpec = scenarioLoader.loadScenarioSpec(templatePath);
                scenarioSpec.validate();
                validateBehaviorSequence(scenarioSpec, ids(cumulative));
                String scenarioText = scenarioRenderer.render(scenarioSpec);
                require(scenarioSpec.equals(scenarioLoader.loadScenarioSpecFromString(scenarioText)),
                        "Follow-up scenario DSL failed round-trip validation");

                Path branchDirectory = Files.createDirectory(staging.resolve("branch-" + branchId));
                for (Path source : sourcePaths) {
                    if (!source.equals(deviationPath) && !source.equals(scenarioPath)) {
                        Files.copy(source, branchDirectory.resolve(source.getFileName()));
                    }
                }
                Files.writeString(branchDirectory.resolve(DEVIATION), deviationText,
                        StandardCharsets.UTF_8);
                Files.writeString(branchDirectory.resolve(SCENARIO), scenarioText,
                        StandardCharsets.UTF_8);
                Map<String, String> outputHashes = fileHashes(List.of(
                        branchDirectory.resolve(PROFILE), branchDirectory.resolve(DEVIATION),
                        branchDirectory.resolve(SCENARIO)));
                for (String name : VALUE_DOMAINS) {
                    Path valueDomain = branchDirectory.resolve(name);
                    if (Files.isRegularFile(valueDomain)) {
                        outputHashes.put(name, sha256(valueDomain));
                    }
                }
                Map<String, Object> source = new LinkedHashMap<>();
                source.put("run_id", runId);
                source.put("case_id", caseId);
                source.put("parent_case_fingerprint", parentFingerprint);
                source.put("profile_binding_id", bindingId);
                source.put("first_failure_evidence_id", failureEvidenceId);
                if (amendmentRecords.size() == 1) {
                    source.put("selected_parent_wire_action_index",
                            amendmentRecords.get(0).get("reviewed_parent_occurrence_action_index"));
                }
                source.put("input_hashes", sourceHashes);
                Map<String, Object> mappingRef = new LinkedHashMap<>();
                mappingRef.put("id", mappingId);
                mappingRef.put("branch_id", branchId);
                mappingRef.put("registry_sha256", sha256(registryPath));
                mappingRef.put("scenario_template_sha256", templateHash);
                mappingRef.put("ordered_insertions", placementRecords);
                mappingRef.put("original_amendments", amendmentRecords);
                Map<String, Object> branchManifest = new LinkedHashMap<>();
                branchManifest.put("schema_version", SCHEMA_VERSION);
                branchManifest.put("kind", "composed_followup_dsl_branch");
                branchManifest.put("branch_id", branchId);
                branchManifest.put("source", source);
                branchManifest.put("mapping", mappingRef);
                branchManifest.put("additional_deviation_count", testerDeviationCount);
                branchManifest.put("target_model_alignment_count", targetAlignmentCount);
                branchManifest.put("additional_behavior_block_count", blocks.size());
                branchManifest.put("amended_original_behavior_count", amendmentRecords.size());
                branchManifest.put("max_additional_deviations", maxAdditional);
                branchManifest.put("ordered_behavior_ids", ids(cumulative));
                branchManifest.put("output_hashes", outputHashes);
                Path branchManifestPath = branchDirectory.resolve("branch-manifest.json");
                writeJson(branchManifestPath, branchManifest);
                Map<String, Object> branchEntry = new LinkedHashMap<>();
                branchEntry.put("branch_id", branchId);
                branchEntry.put("directory", "branch-" + branchId);
                branchEntry.put("manifest_sha256", sha256(branchManifestPath));
                branchEntries.add(branchEntry);
            }
            Map<String, Object> rootManifest = new LinkedHashMap<>();
            rootManifest.put("schema_version", SCHEMA_VERSION);
            rootManifest.put("kind", "composed_followup_dsl_generation");
            rootManifest.put("run_id", runId);
            rootManifest.put("case_id", caseId);
            rootManifest.put("mapping_id", mappingId);
            rootManifest.put("branch_count", branchEntries.size());
            rootManifest.put("branches", branchEntries);
            Path rootManifestPath = staging.resolve("followup-manifest.json");
            writeJson(rootManifestPath, rootManifest);
            try {
                Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(staging, destination);
            }
            return destination.resolve("followup-manifest.json");
        } catch (IOException | RuntimeException failure) {
            deleteTree(staging);
            throw failure;
        }
    }

    private void validateSource(JsonNode source, BehaviorDeviationSpecification original,
                                Path deviationPath, Path scenarioPath) throws IOException {
        require(source.isObject(), "Mapping source must be an object");
        JsonNode expected = source.path("initial_behavior_ids");
        require(expected.isArray() && !expected.isEmpty(),
                "Mapping source requires ordered initial_behavior_ids");
        List<String> expectedIds = new ArrayList<>();
        expected.forEach(item -> {
            require(item.isTextual() && item.asText().matches("[A-Za-z_][A-Za-z0-9_-]*"),
                    "Invalid initial BehaviorId");
            expectedIds.add(item.asText());
        });
        require(expectedIds.equals(ids(original.getBehaviorSpecs())),
                "Mapping initial_behavior_ids differ from parent deviation DSL");
        require(sha256(deviationPath).equals(digestText(source, "initial_deviation_sha256")),
                "Mapping initial_deviation_sha256 differs from parent deviation DSL");
        require(sha256(scenarioPath).equals(digestText(source, "initial_scenario_sha256")),
                "Mapping initial_scenario_sha256 differs from parent scenario DSL");
    }

    private static void validateBehaviorSequence(ScenarioSpec scenario, List<String> orderedIds) {
        Map<String, String> propositions = new LinkedHashMap<>();
        for (ScenarioSpec.PropositionDeclaration declaration : scenario.getPropositionDeclarations()) {
            if (declaration instanceof ScenarioSpec.ActionPropositionDeclaration action) {
                String label = ruleLabel(action.expression());
                if (label != null) {
                    propositions.put(action.name(), label);
                }
            }
        }
        List<String> executed = new ArrayList<>();
        collectBehaviorReferences(scenario.getCurrentScenarioProperty(), propositions,
                new LinkedHashSet<>(orderedIds), executed, false);
        require(executed.equals(orderedIds),
                "ScenarioProperty must execute all cumulative BehaviorIds exactly once in DSL order: "
                        + orderedIds + "; observed " + executed);
    }

    private static String ruleLabel(ActionExpression expression) {
        if (expression instanceof ActionExpression.Atom atom) {
            return "ruleLabel".equals(atom.field()) ? atom.value().source() : null;
        }
        if (expression instanceof ActionExpression.Binary binary
                && binary.operator() == ActionExpression.Operator.AND) {
            String left = ruleLabel(binary.left());
            String right = ruleLabel(binary.right());
            require(left == null || right == null || left.equals(right),
                    "Ambiguous ruleLabel proposition in scenario template");
            return left != null ? left : right;
        }
        return null;
    }

    private static void collectBehaviorReferences(ScenarioExpression expression,
                                                  Map<String, String> propositions,
                                                  Set<String> behaviorIds,
                                                  List<String> result,
                                                  boolean conditional) {
        if (expression instanceof ScenarioExpression.Reference reference) {
            String behavior = propositions.get(reference.name());
            if (behaviorIds.contains(behavior)) {
                require(!conditional,
                        "Cumulative BehaviorId cannot be inside choice or repetition: " + behavior);
                result.add(behavior);
            }
        } else if (expression instanceof ScenarioExpression.Sequence sequence) {
            collectBehaviorReferences(sequence.left(), propositions, behaviorIds, result, conditional);
            collectBehaviorReferences(sequence.right(), propositions, behaviorIds, result, conditional);
        } else if (expression instanceof ScenarioExpression.Star star) {
            collectBehaviorReferences(star.expression(), propositions, behaviorIds, result, true);
        } else if (expression instanceof ScenarioExpression.Choice choice) {
            collectBehaviorReferences(choice.left(), propositions, behaviorIds, result, true);
            collectBehaviorReferences(choice.right(), propositions, behaviorIds, result, true);
        } else if (expression instanceof ScenarioExpression.Step step
                && step.expression() instanceof StepExpression.Reference reference) {
            String behavior = propositions.get(reference.name());
            if (behaviorIds.contains(behavior)) {
                require(!conditional,
                        "Cumulative BehaviorId cannot be inside choice or repetition: " + behavior);
                result.add(behavior);
            }
        }
    }

    private BehaviorSpec parseBlock(JsonNode block) {
        String id = identifier(block, "behavior_id");
        String dsl = "BehaviorDeviationSpecification:\n"
                + "  - BehaviorId: " + id + "\n"
                + "    Conditions: " + text(block, "conditions") + "\n"
                + "    Modifications: " + text(block, "modifications") + "\n";
        List<BehaviorSpec> parsed = behaviorLoader
                .loadBehaviorDeviationSpecificationFromString(dsl).getBehaviorSpecs();
        require(parsed.size() == 1 && id.equals(parsed.get(0).getBehaviorId()),
                "Insertion must parse to one BehaviorId block");
        require(!parsed.get(0).getModificationSpecs().isEmpty(),
                "Insertion must contain modifications");
        return parsed.get(0);
    }

    private static boolean targetAlignment(BehaviorSpec block, String targetNode) {
        return hasPositiveNode(block.getActionCondition(), targetNode)
                && block.getModificationSpecs().stream().allMatch(modification ->
                        modification instanceof BehaviorModificationSpec.NoCheck
                                || modification instanceof BehaviorModificationSpec.SetFeature);
    }

    private static boolean testerDeviation(BehaviorSpec block, String testerNode,
                                           String targetNode) {
        List<BehaviorModificationSpec> modifications = block.getModificationSpecs();
        if (hasPositiveNode(block.getActionCondition(), targetNode)
                || modifications.stream().anyMatch(modification ->
                        !(modification instanceof BehaviorModificationSpec.AddMessage
                                || modification instanceof BehaviorModificationSpec.RemoveMessage
                                || modification instanceof BehaviorModificationSpec.SetMessage
                                || modification instanceof BehaviorModificationSpec.Skip
                                || modification instanceof BehaviorModificationSpec.Inject))) {
            return false;
        }
        String injectRule = testerNode.equals("client") ? "injectClient" : "injectServer";
        boolean hasInject = modifications.stream().anyMatch(
                modification -> modification instanceof BehaviorModificationSpec.Inject);
        if (hasInject) {
            // P5 may specify fields of the injected message in the same RHS.
            // Injection must build the message first; subsequent P1-P3 edits
            // apply to that record in their written order. The whole block
            // remains one tester-sent deviation for N accounting.
            return modifications.get(0) instanceof BehaviorModificationSpec.Inject
                    && modifications.stream().skip(1).allMatch(modification ->
                            modification instanceof BehaviorModificationSpec.AddMessage
                                    || modification instanceof BehaviorModificationSpec.RemoveMessage
                                    || modification instanceof BehaviorModificationSpec.SetMessage)
                    && hasPositiveRuleLabel(block.getActionCondition(), injectRule);
        }
        return hasPositiveNode(block.getActionCondition(), testerNode)
                && (hasPositiveAtom(block.getActionCondition(), "event", "send")
                    || hasPositiveBuildRuleLabel(block.getActionCondition()));
    }

    private static boolean hasPositiveRuleLabel(ActionExpression condition, String label) {
        return hasPositiveAtom(condition, "ruleLabel", label);
    }

    private static boolean hasPositiveBuildRuleLabel(ActionExpression condition) {
        if (condition instanceof ActionExpression.Atom atom) {
            return atom.field().equals("ruleLabel")
                    && atom.value().source().startsWith("build");
        }
        if (condition instanceof ActionExpression.Binary binary
                && binary.operator() == ActionExpression.Operator.AND) {
            return hasPositiveBuildRuleLabel(binary.left())
                    || hasPositiveBuildRuleLabel(binary.right());
        }
        return false;
    }

    private static boolean hasPositiveAtom(ActionExpression condition, String field, String value) {
        if (condition instanceof ActionExpression.Atom atom) {
            return atom.field().equals(field) && atom.value().source().equals(value);
        }
        if (condition instanceof ActionExpression.Binary binary
                && binary.operator() == ActionExpression.Operator.AND) {
            return hasPositiveAtom(binary.left(), field, value)
                    || hasPositiveAtom(binary.right(), field, value);
        }
        return false;
    }

    private static boolean hasPositiveNode(ActionExpression condition, String targetNode) {
        if (condition instanceof ActionExpression.Atom atom) {
            return atom.field().equals("node") && atom.value().source().equals(targetNode);
        }
        if (condition instanceof ActionExpression.Binary binary
                && binary.operator() == ActionExpression.Operator.AND) {
            return hasPositiveNode(binary.left(), targetNode)
                    || hasPositiveNode(binary.right(), targetNode);
        }
        return false;
    }

    /**
     * Refines one reviewed occurrence of an initial deviation without replacing its
     * wire mutation. The parent DSL is kept in the branch manifest by hash, and
     * the appended mutations remain visible in the cumulative DSL and audit record.
     */
    private OriginalAmendment amendOriginal(BehaviorSpec original, JsonNode amendment,
                                            String targetNode, String testerNode) {
        BehaviorDeviationSpecification one = new BehaviorDeviationSpecification();
        one.addBehaviorSpec(original);
        String rendered = behaviorRenderer.render(one);
        String originalConditions = valueOnLine(rendered, "    Conditions: ");
        String originalModifications = valueOnLine(rendered, "    Modifications: ");
        require(originalConditions.equals(text(amendment, "expected_conditions")),
                "Original amendment expected_conditions differ from parent BehaviorId: "
                        + original.getBehaviorId());
        require(originalModifications.equals(text(amendment, "expected_modifications")),
                "Original amendment expected_modifications differ from parent BehaviorId: "
                        + original.getBehaviorId());
        String replacementConditions = singleLine(amendment, "replacement_conditions");
        boolean hasAppend = amendment.has("append_modifications");
        String appendModifications = hasAppend
                ? singleLine(amendment, "append_modifications") : "";
        require(hasAppend || !replacementConditions.equals(originalConditions),
                "Original amendment must change conditions or append modifications");
        String cumulativeModifications = hasAppend
                ? originalModifications + " and " + appendModifications : originalModifications;
        String amendedText = rendered
                .replace("    Conditions: " + originalConditions + System.lineSeparator(),
                        "    Conditions: " + replacementConditions + System.lineSeparator())
                .replace("    Modifications: " + originalModifications + System.lineSeparator(),
                        "    Modifications: " + cumulativeModifications + System.lineSeparator());
        List<BehaviorSpec> parsed = behaviorLoader
                .loadBehaviorDeviationSpecificationFromString(amendedText).getBehaviorSpecs();
        require(parsed.size() == 1, "Original amendment must parse to one BehaviorId block");
        BehaviorSpec amended = parsed.get(0);
        require(original.getBehaviorId().equals(amended.getBehaviorId())
                        && original.getParameterDeclarations().equals(amended.getParameterDeclarations())
                        && original.getParameterInstances().equals(amended.getParameterInstances()),
                "Original amendment changed BehaviorId or parameter bindings");
        List<mta.user.behavior.BehaviorModificationSpec> sourceModifications =
                original.getModificationSpecs();
        require(amended.getModificationSpecs().size() >= sourceModifications.size()
                        && amended.getModificationSpecs().subList(0, sourceModifications.size())
                                .equals(sourceModifications)
                        && (hasAppend
                            ? amended.getModificationSpecs().size() > sourceModifications.size()
                            : amended.getModificationSpecs().size() == sourceModifications.size()),
                "Original amendment must preserve all original modifications as a prefix");
        List<BehaviorModificationSpec> appended = amended.getModificationSpecs()
                .subList(sourceModifications.size(), amended.getModificationSpecs().size());
        if (appended.stream().anyMatch(modification ->
                modification instanceof BehaviorModificationSpec.NoCheck
                        || modification instanceof BehaviorModificationSpec.SetFeature)) {
            require(hasPositiveNode(amended.getActionCondition(), targetNode)
                            && !hasPositiveNode(amended.getActionCondition(), testerNode),
                    "Original amendment noCheck/setF requires an explicit target node");
        }
        return new OriginalAmendment(amended, originalConditions, replacementConditions,
                originalModifications, appendModifications, cumulativeModifications);
    }

    private static String valueOnLine(String source, String prefix) {
        for (String line : source.split("\\R")) {
            if (line.startsWith(prefix)) {
                return line.substring(prefix.length());
            }
        }
        throw new IllegalArgumentException("Missing rendered DSL line: " + prefix.strip());
    }

    private static String singleLine(JsonNode node, String key) {
        String value = text(node, key);
        require(!value.contains("\n") && !value.contains("\r"),
                key + " must be a single DSL line");
        return value;
    }

    private record OriginalAmendment(BehaviorSpec behavior, String originalConditions,
                                     String replacementConditions, String originalModifications,
                                     String appendModifications, String cumulativeModifications) { }

    private static String placementAnchor(JsonNode placement) {
        require(placement.isObject() && placement.size() == 1,
                "Placement must contain exactly one before or after anchor");
        String direction = placement.has("before") ? "before" : "after";
        require(placement.has(direction), "Placement must be before or after");
        return identifier(placement, direction);
    }

    private static Path relativeTemplate(Path registryPath, String relative) throws IOException {
        Path subpath = Path.of(relative);
        require(!subpath.isAbsolute() && !subpath.getFileName().toString().isBlank(),
                "Scenario template path must be relative to the registry");
        Path base = registryPath.toAbsolutePath().normalize().getParent();
        Path template = base.resolve(subpath).normalize();
        require(template.startsWith(base), "Scenario template escapes mapping registry directory");
        Path checked = file(template).toRealPath();
        require(checked.startsWith(base.toRealPath()),
                "Scenario template escapes mapping registry directory");
        return checked;
    }

    private static void uniqueIds(List<BehaviorSpec> behaviors) {
        Set<String> ids = new LinkedHashSet<>();
        for (BehaviorSpec behavior : behaviors) {
            require(ids.add(behavior.getBehaviorId()),
                    "Duplicate initial BehaviorId: " + behavior.getBehaviorId());
        }
    }

    private static List<String> ids(List<BehaviorSpec> behaviors) {
        return behaviors.stream().map(BehaviorSpec::getBehaviorId).toList();
    }

    private static int indexOf(List<BehaviorSpec> behaviors, String id) {
        for (int index = 0; index < behaviors.size(); index++) {
            if (id.equals(behaviors.get(index).getBehaviorId())) {
                return index;
            }
        }
        return -1;
    }

    private static JsonNode findById(JsonNode array, String id, String label) {
        require(array.isArray(), label + " list must be an array");
        JsonNode found = null;
        for (JsonNode entry : array) {
            if (id.equals(entry.path("id").asText(null))) {
                require(found == null, "Duplicate " + label + " ID: " + id);
                found = entry;
            }
        }
        require(found != null, "Unknown " + label + " ID: " + id);
        return found;
    }

    private JsonNode readObject(Path path, String label) throws IOException {
        JsonNode value = json.readTree(file(path).toFile());
        require(value != null && value.isObject(), label + " must be a JSON object");
        return value;
    }

    private static Path file(Path path) throws IOException {
        Path normalized = path.toAbsolutePath().normalize();
        require(Files.isRegularFile(normalized), "Missing file: " + normalized);
        return normalized;
    }

    private static String text(JsonNode node, String key) {
        JsonNode value = node.path(key);
        require(value.isTextual() && !value.asText().isBlank(), key + " must be nonblank text");
        return value.asText();
    }

    private static String identifier(JsonNode node, String key) {
        String value = text(node, key);
        require(value.matches("[A-Za-z_][A-Za-z0-9_-]*"), key + " must be a DSL identifier");
        return value;
    }

    private static String digestText(JsonNode node, String key) {
        String value = text(node, key);
        require(value.matches("[0-9a-f]{64}"), key + " must be a lowercase SHA-256 digest");
        return value;
    }

    private static Map<String, String> fileHashes(List<Path> paths) throws IOException {
        Map<String, String> hashes = new LinkedHashMap<>();
        for (Path path : paths) {
            hashes.put(path.getFileName().toString(), sha256(path));
        }
        return hashes;
    }

    private static String sha256(Path path) throws IOException {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(path)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable", error);
        }
    }

    private void writeJson(Path path, Map<String, Object> value) throws IOException {
        json.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), value);
    }

    private static void deleteTree(Path directory) throws IOException {
        if (!Files.exists(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
