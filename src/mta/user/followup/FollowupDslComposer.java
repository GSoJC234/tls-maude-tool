package mta.user.followup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorSpec;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.common.ActionExpression;
import mta.user.common.ScenarioExpression;
import mta.user.common.StepExpression;
import mta.user.exploitability.BehaviorDslRenderer;
import mta.user.exploitability.ScenarioDslRenderer;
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
        require(maxAdditional >= 1 && maxAdditional <= 5,
                "max_additional_deviations must be between 1 and 5");

        Path inputDirectory = Path.of(text(request, "input_dir")).toAbsolutePath().normalize();
        Path registryPath = file(Path.of(text(request, "mapping_registry")));
        Path profilePath = file(inputDirectory.resolve(PROFILE));
        Path deviationPath = file(inputDirectory.resolve(DEVIATION));
        Path scenarioPath = file(inputDirectory.resolve(SCENARIO));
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
                JsonNode blocks = branch.path("ordered_blocks");
                require(blocks.isArray() && !blocks.isEmpty() && blocks.size() <= maxAdditional,
                        "Branch must add 1..max_additional_deviations ordered blocks");
                List<Map<String, String>> placementRecords = new ArrayList<>();
                for (JsonNode block : blocks) {
                    BehaviorSpec added = parseBlock(block);
                    String anchor = placementAnchor(block.path("placement"));
                    boolean before = block.path("placement").has("before");
                    require(cumulative.stream().noneMatch(item -> item.getBehaviorId()
                            .equals(added.getBehaviorId())),
                            "Duplicate BehaviorId: " + added.getBehaviorId());
                    int index = indexOf(cumulative, anchor);
                    require(index >= 0, "Unknown placement anchor: " + anchor);
                    cumulative.add(before ? index : index + 1, added);
                    placementRecords.add(Map.of("behavior_id", added.getBehaviorId(),
                            "relative_to", anchor, "position", before ? "before" : "after"));
                }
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
                source.put("input_hashes", sourceHashes);
                Map<String, Object> mappingRef = new LinkedHashMap<>();
                mappingRef.put("id", mappingId);
                mappingRef.put("branch_id", branchId);
                mappingRef.put("registry_sha256", sha256(registryPath));
                mappingRef.put("scenario_template_sha256", templateHash);
                mappingRef.put("ordered_insertions", placementRecords);
                Map<String, Object> branchManifest = new LinkedHashMap<>();
                branchManifest.put("schema_version", SCHEMA_VERSION);
                branchManifest.put("kind", "composed_followup_dsl_branch");
                branchManifest.put("branch_id", branchId);
                branchManifest.put("source", source);
                branchManifest.put("mapping", mappingRef);
                branchManifest.put("additional_deviation_count", blocks.size());
                branchManifest.put("max_additional_deviations", maxAdditional);
                branchManifest.put("ordered_behavior_ids", ids(cumulative));
                branchManifest.put("output_hashes", outputHashes);
                Path branchManifestPath = branchDirectory.resolve("branch-manifest.json");
                writeJson(branchManifestPath, branchManifest);
                branchEntries.add(Map.of("branch_id", branchId,
                        "directory", "branch-" + branchId,
                        "manifest_sha256", sha256(branchManifestPath)));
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
