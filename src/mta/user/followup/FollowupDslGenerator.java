package mta.user.followup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorModificationSpec;
import mta.user.behavior.BehaviorSpec;
import mta.user.behavior.BehaviorSpecLoader;
import mta.user.common.ActionExpression;
import mta.user.common.ScenarioExpression;
import mta.user.common.StateExpression;
import mta.user.common.StepExpression;
import mta.user.common.UserTerm;
import mta.user.exploitability.BehaviorDslRenderer;
import mta.user.exploitability.ScenarioDslRenderer;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileLoader;
import mta.user.profile.TLSProfiles;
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
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Produces cumulative, parser-validated follow-up DSL without changing the
 * original Test Case or the legacy MITM exploitability derivation path.
 * The mapping registry is reviewed input data; this class never infers an RFC
 * requirement or judges whether the target actually accepted a deviation.
 */
public final class FollowupDslGenerator {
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

    public Path generate(Path requestPath, Path outputDirectory) throws IOException {
        JsonNode request = readObject(requestPath, "request");
        require(request.path("schema_version").asInt(-1) == SCHEMA_VERSION,
                "Request schema_version must be 1");
        String runId = requiredText(request, "run_id");
        String caseId = requiredText(request, "case_id");
        String bindingId = requiredText(request, "profile_binding_id");
        String evidenceId = requiredText(request, "acceptance_evidence_id");
        String acceptedField = requiredText(request, "accepted_field");
        String mappingId = requiredText(request, "mapping_id");
        int maxAdditional = request.path("max_additional_deviations").asInt(-1);
        require(maxAdditional >= 1 && maxAdditional <= 5,
                "max_additional_deviations must be between 1 and 5");
        JsonNode extras = request.path("extra_templates");
        require(extras.isMissingNode() || extras.isArray(), "extra_templates must be an array");
        require(extras.isMissingNode() || extras.isEmpty(),
                "extra_templates are not supported by this first follow-up pilot; no template was applied");

        Path inputDirectory = Path.of(requiredText(request, "input_dir")).toAbsolutePath().normalize();
        Path registryPath = Path.of(requiredText(request, "mapping_registry"))
                .toAbsolutePath().normalize();
        Path profilePath = requiredFile(inputDirectory.resolve(PROFILE));
        Path deviationPath = requiredFile(inputDirectory.resolve(DEVIATION));
        Path scenarioPath = requiredFile(inputDirectory.resolve(SCENARIO));
        List<Path> inputs = new ArrayList<>(List.of(profilePath, deviationPath, scenarioPath));
        for (String name : VALUE_DOMAINS) {
            Path optional = inputDirectory.resolve(name);
            if (Files.exists(optional)) {
                inputs.add(requiredFile(optional));
            }
        }
        require(inputs.size() <= 4, "Only one value-domain DSL is allowed");
        BehaviorDeviationSpecification source = behaviorLoader.loadBehaviorDeviationSpecification(deviationPath);
        require(source.getBehaviorSpecs().size() == 1,
                "The first follow-up pilot requires exactly one original BehaviorId");
        BehaviorSpec initialBehavior = source.getBehaviorSpecs().get(0);
        ScenarioSpec originalScenario = scenarioLoader.loadScenarioSpec(scenarioPath);
        originalScenario.validate();

        JsonNode registry = readObject(registryPath, "D5 mapping registry");
        require(registry.path("schema_version").asInt(-1) == SCHEMA_VERSION,
                "D5 mapping registry schema_version must be 1");
        JsonNode mapping = findById(registry.path("mappings"), mappingId, "D5 mapping");
        require(acceptedField.equals(requiredText(mapping, "accepted_field")),
                "accepted_field differs from selected D5 mapping");
        validateMappingKey(mapping.path("key"), profilePath, initialBehavior, acceptedField);
        JsonNode branches = mapping.path("branches");
        require(branches.isArray() && !branches.isEmpty(), "D5 mapping must contain branches");

        Path destination = outputDirectory.toAbsolutePath().normalize();
        require(!Files.exists(destination), "Output directory already exists: " + destination);
        Path parent = destination.getParent();
        require(parent != null && Files.isDirectory(parent),
                "Output parent directory does not exist: " + parent);
        Path staging = Files.createDirectory(parent.resolve("." + destination.getFileName()
                + ".staging-" + UUID.randomUUID()));
        try {
            Map<String, String> inputHashes = fileHashes(inputs);
            List<Map<String, Object>> branchEntries = new ArrayList<>();
            Set<String> branchIds = new LinkedHashSet<>();
            for (JsonNode branch : branches) {
                String branchId = requiredIdentifier(branch, "id");
                require(branchIds.add(branchId), "Duplicate D5 branch ID: " + branchId);
                JsonNode acceptance = branch.path("acceptance");
                BehaviorSpec acceptanceBehavior = parseAcceptance(acceptance);
                require("after_first_deviation".equals(requiredText(acceptance, "phase")),
                        "D5 acceptance phase must be after_first_deviation");
                require(requiredText(mapping.path("key"), "receive_rule").equals(
                                actionValue(acceptanceBehavior.getActionCondition(), "ruleLabel")),
                        "D5 acceptance receive rule differs from mapping key");
                require(requiredText(mapping.path("key"), "target_role").equalsIgnoreCase(
                                actionValue(acceptanceBehavior.getActionCondition(), "node")),
                        "D5 acceptance node differs from target role");
                require(!initialBehavior.getBehaviorId().equals(acceptanceBehavior.getBehaviorId()),
                        "Acceptance BehaviorId duplicates the first deviation");
                List<BehaviorSpec> continuations = new ArrayList<>();
                JsonNode continuationNodes = branch.path("continuations");
                require(continuationNodes.isMissingNode() || continuationNodes.isArray(),
                        "D5 continuations must be an array");
                if (continuationNodes.isArray()) {
                    for (JsonNode continuation : continuationNodes) {
                        require("after_target_acceptance".equals(requiredText(continuation, "phase")),
                                "D5 continuation phase must be after_target_acceptance");
                        BehaviorSpec behavior = parseAcceptance(continuation);
                        require(actionValue(behavior.getActionCondition(), "ruleLabel") != null
                                && actionValue(behavior.getActionCondition(), "node") != null,
                                "D5 continuation must identify a rule and node");
                        continuations.add(behavior);
                    }
                }
                require(1 + continuations.size() <= maxAdditional,
                        "D5 branch exceeds additional deviation limit");
                Set<String> behaviorIds = new LinkedHashSet<>();
                behaviorIds.add(initialBehavior.getBehaviorId());
                require(behaviorIds.add(acceptanceBehavior.getBehaviorId()),
                        "Acceptance BehaviorId duplicates the first deviation");
                for (BehaviorSpec behavior : continuations) {
                    require(behaviorIds.add(behavior.getBehaviorId()),
                            "D5 continuation BehaviorId is duplicated");
                }

                BehaviorDeviationSpecification cumulative = new BehaviorDeviationSpecification();
                cumulative.addBehaviorSpec(initialBehavior);
                cumulative.addBehaviorSpec(acceptanceBehavior);
                continuations.forEach(cumulative::addBehaviorSpec);
                ScenarioSpec followupScenario = followupScenario(
                        originalScenario, new ArrayList<>(behaviorIds));
                String deviationText = behaviorRenderer.render(cumulative);
                String scenarioText = scenarioRenderer.render(followupScenario);
                require(cumulative.getBehaviorSpecs().equals(behaviorLoader
                                .loadBehaviorDeviationSpecificationFromString(deviationText).getBehaviorSpecs()),
                        "Cumulative deviation DSL failed round-trip validation");
                require(scenarioText.equals(scenarioRenderer.render(scenarioLoader
                                .loadScenarioSpecFromString(scenarioText))),
                        "Follow-up scenario DSL failed round-trip validation");

                Path branchDirectory = Files.createDirectory(staging.resolve("branch-" + branchId));
                for (Path input : inputs) {
                    if (input.equals(deviationPath) || input.equals(scenarioPath)) {
                        continue;
                    }
                    Files.copy(input, branchDirectory.resolve(input.getFileName()));
                }
                Files.writeString(branchDirectory.resolve(DEVIATION), deviationText, StandardCharsets.UTF_8);
                Files.writeString(branchDirectory.resolve(SCENARIO), scenarioText, StandardCharsets.UTF_8);
                Map<String, String> outputHashes = fileHashes(List.of(
                        branchDirectory.resolve(PROFILE), branchDirectory.resolve(DEVIATION),
                        branchDirectory.resolve(SCENARIO)));
                for (String name : VALUE_DOMAINS) {
                    Path valueDomain = branchDirectory.resolve(name);
                    if (Files.exists(valueDomain)) {
                        outputHashes.put(name, sha256(valueDomain));
                    }
                }
                Map<String, Object> sourceRef = new LinkedHashMap<>();
                sourceRef.put("run_id", runId);
                sourceRef.put("case_id", caseId);
                sourceRef.put("profile_binding_id", bindingId);
                sourceRef.put("acceptance_evidence_id", evidenceId);
                sourceRef.put("accepted_field", acceptedField);
                sourceRef.put("input_hashes", inputHashes);
                Map<String, Object> mappingRef = new LinkedHashMap<>();
                mappingRef.put("id", mappingId);
                mappingRef.put("branch_id", branchId);
                mappingRef.put("registry_sha256", sha256(registryPath));
                Map<String, Object> manifest = new LinkedHashMap<>();
                manifest.put("schema_version", SCHEMA_VERSION);
                manifest.put("kind", "followup_dsl_branch");
                manifest.put("branch_id", branchId);
                manifest.put("source", sourceRef);
                manifest.put("mapping", mappingRef);
                manifest.put("additional_deviation_count", 1 + continuations.size());
                manifest.put("max_additional_deviations", maxAdditional);
                manifest.put("ordered_behavior_ids", new ArrayList<>(behaviorIds));
                manifest.put("output_hashes", outputHashes);
                writeJson(branchDirectory.resolve("branch-manifest.json"), manifest);
                branchEntries.add(Map.of("branch_id", branchId,
                        "directory", "branch-" + branchId,
                        "manifest_sha256", sha256(branchDirectory.resolve("branch-manifest.json"))));
            }
            Map<String, Object> rootManifest = new LinkedHashMap<>();
            rootManifest.put("schema_version", SCHEMA_VERSION);
            rootManifest.put("kind", "followup_dsl_generation");
            rootManifest.put("run_id", runId);
            rootManifest.put("case_id", caseId);
            rootManifest.put("mapping_id", mappingId);
            rootManifest.put("branch_count", branchEntries.size());
            rootManifest.put("branches", branchEntries);
            writeJson(staging.resolve("followup-manifest.json"), rootManifest);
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

    private BehaviorSpec parseAcceptance(JsonNode node) {
        require(node.isObject(), "D5 branch must contain an acceptance object");
        String id = requiredIdentifier(node, "behavior_id");
        String conditions = requiredText(node, "conditions");
        String modifications = requiredText(node, "modifications");
        require(modifications.contains("noCheck("),
                "D5 acceptance must include noCheck; setF may be combined in the same block");
        String dsl = "BehaviorDeviationSpecification:\n"
                + "  - BehaviorId: " + id + "\n"
                + "    Conditions: " + conditions + "\n"
                + "    Modifications: " + modifications + "\n";
        BehaviorDeviationSpecification parsed = behaviorLoader
                .loadBehaviorDeviationSpecificationFromString(dsl);
        require(parsed.getBehaviorSpecs().size() == 1,
                "D5 acceptance must be exactly one BehaviorId block");
        return parsed.getBehaviorSpecs().get(0);
    }

    private void validateMappingKey(JsonNode key, Path profilePath,
                                    BehaviorSpec initialBehavior, String acceptedField) {
        require(key.isObject(), "D5 mapping must contain a key object");
        TLSProfiles profiles = new TLSProfileLoader().loadTLSProfiles(profilePath);
        TLSProfile target = profiles.getTarget();
        require(target != null && target.getTlsRole() != null,
                "Concrete profile has no target role");
        List<UserTerm> versions = target.getRawFields().get("Version");
        require(versions != null && versions.size() == 1,
                "Concrete target profile must have one TLS Version");
        require(requiredText(key, "tls_version").equals(versions.get(0).source()),
                "D5 TLS version differs from concrete target profile");
        require(requiredText(key, "target_role").equalsIgnoreCase(target.getTlsRole().name()),
                "D5 target role differs from concrete target profile");
        require(requiredText(key, "message_type").equals(
                        actionValue(initialBehavior.getActionCondition(), "ruleMsgType")),
                "D5 message type differs from first deviation");
        String operation = requiredText(key, "mutation_operation");
        require(initialBehavior.getModificationSpecs().size() == 1,
                "First deviation must contain one modification");
        BehaviorModificationSpec mutation = initialBehavior.getModificationSpecs().get(0);
        UserTerm field;
        UserTerm value = null;
        if ("setM".equals(operation) && mutation instanceof BehaviorModificationSpec.SetMessage set) {
            field = set.field();
            value = set.value();
        } else if ("add".equals(operation) && mutation instanceof BehaviorModificationSpec.AddMessage add) {
            field = add.field();
            value = add.value();
        } else if ("remove".equals(operation)
                && mutation instanceof BehaviorModificationSpec.RemoveMessage remove) {
            field = remove.field();
            require(key.path("mutation_value").isMissingNode(),
                    "D5 remove mapping must omit mutation_value");
        } else {
            throw new IllegalArgumentException(
                    "First deviation must match the mapping mutation operation (setM, add, or remove)");
        }
        require(acceptedField.equals(field.source()),
                "Accepted field differs from first deviation mutation");
        if (value != null) {
            require(requiredText(key, "mutation_value").equals(value.source()),
                    "D5 mutation value differs from first deviation");
        }
    }

    private static String actionValue(ActionExpression expression, String field) {
        if (expression instanceof ActionExpression.Atom atom) {
            return field.equals(atom.field()) ? atom.value().source() : null;
        }
        if (expression instanceof ActionExpression.Binary binary
                && binary.operator() == ActionExpression.Operator.AND) {
            String left = actionValue(binary.left(), field);
            String right = actionValue(binary.right(), field);
            require(left == null || right == null || left.equals(right),
                    "Ambiguous action condition field: " + field);
            return left != null ? left : right;
        }
        return null;
    }

    private ScenarioSpec followupScenario(ScenarioSpec original, List<String> behaviorIds) {
        ScenarioSpec result = new ScenarioSpec();
        boolean hasHandshakeDone = false;
        Set<String> names = new LinkedHashSet<>();
        for (ScenarioSpec.PropositionDeclaration declaration : original.getPropositionDeclarations()) {
            names.add(declaration.name());
            if (declaration instanceof ScenarioSpec.StatePropositionDeclaration state) {
                result.addStateProposition(state.name(), state.expression());
                hasHandshakeDone |= "handshakeDone".equals(state.name());
            } else if (declaration instanceof ScenarioSpec.ActionPropositionDeclaration action) {
                result.addActionProposition(action.name(), action.expression());
            }
        }
        if (!hasHandshakeDone) {
            result.addStateProposition("handshakeDone", new StateExpression.Binary(
                    StateExpression.Operator.AND,
                    new StateExpression.Atom(new UserTerm.Atom("server"), "state",
                            new UserTerm.Atom("done")),
                    new StateExpression.Atom(new UserTerm.Atom("client"), "state",
                            new UserTerm.Atom("done"))));
            names.add("handshakeDone");
        }
        List<String> propositionNames = new ArrayList<>();
        for (int index = 0; index < behaviorIds.size(); index++) {
            String prefix = index == 0 ? "followupInitialDeviation"
                    : index == 1 ? "followupAcceptance" : "followupContinuation" + (index - 1);
            String name = uniqueName(prefix, names);
            result.addActionProposition(name,
                    new ActionExpression.Atom("ruleLabel", new UserTerm.Atom(behaviorIds.get(index))));
            propositionNames.add(name);
        }
        ScenarioExpression any = new ScenarioExpression.Star(
                new ScenarioExpression.Step(new StepExpression.AnyStep()));
        ScenarioExpression sequence = any;
        propositionNames.add("handshakeDone");
        for (String name : propositionNames) {
            sequence = new ScenarioExpression.Sequence(sequence,
                    new ScenarioExpression.Reference(name));
            if (!"handshakeDone".equals(name)) {
                sequence = new ScenarioExpression.Sequence(sequence,
                        any);
            }
        }
        result.declareScenarioProperty(uniqueName("followupHandshake", names), sequence);
        result.validate();
        return result;
    }

    private static String uniqueName(String prefix, Set<String> used) {
        String candidate = prefix;
        for (int suffix = 2; !used.add(candidate); suffix++) {
            candidate = prefix + suffix;
        }
        return candidate;
    }

    private JsonNode readObject(Path path, String label) throws IOException {
        require(Files.isRegularFile(path), "Missing " + label + ": " + path);
        JsonNode node = json.readTree(path.toFile());
        require(node != null && node.isObject(), label + " must be a JSON object");
        return node;
    }

    private static JsonNode findById(JsonNode items, String id, String label) {
        require(items.isArray(), label + " list must be an array");
        JsonNode selected = null;
        for (JsonNode item : items) {
            if (id.equals(item.path("id").asText(null))) {
                require(selected == null, "Duplicate " + label + " ID: " + id);
                selected = item;
            }
        }
        require(selected != null, "Unknown " + label + " ID: " + id);
        return selected;
    }

    private static String requiredText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        require(value.isTextual() && !value.asText().isBlank(),
                field + " must be a nonblank string");
        return value.asText();
    }

    private static String requiredIdentifier(JsonNode node, String field) {
        String value = requiredText(node, field);
        require(value.matches("[A-Za-z_][A-Za-z0-9_-]*"),
                field + " must be a DSL identifier");
        return value;
    }

    private static Path requiredFile(Path path) {
        require(Files.isRegularFile(path), "Missing input file: " + path);
        return path;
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
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(path)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private void writeJson(Path path, Object value) throws IOException {
        json.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), value);
        Files.writeString(path, "\n", StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.APPEND);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) {
            return;
        }
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted((a, b) -> b.compareTo(a)).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
