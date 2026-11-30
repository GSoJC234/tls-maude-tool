package mta.batch;

import mta.maude.module.LifecycleSearchMode;
import mta.user.common.ActionExpression;
import mta.user.common.ScenarioExpression;
import mta.user.common.StepExpression;
import mta.user.common.UserTerm;
import mta.user.profile.TLSProfile;
import mta.user.profile.TLSProfileValueNormalizer;
import mta.user.profile.TLSProfiles;
import mta.user.profile.TLSRole;
import mta.user.scenario.ScenarioSpec;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Selects normal connection paths without changing the source scenario DSL. */
final class LifecycleSearchPlanner {
    private static final Set<String> CONNECTION_RULES = Set.of(
            "close", "connectFull", "connectResumeV2", "connectResumeV3", "renegotiateV2");

    private LifecycleSearchPlanner() { }

    static List<LifecycleSearchMode> modes(TLSProfiles profiles, ScenarioSpec scenario,
                                           boolean oneDeviation) {
        List<LifecycleSearchMode> modes = new ArrayList<>();
        modes.add(LifecycleSearchMode.BASELINE);
        // Legacy fixtures select connection actions in their own ScenarioProperty.
        // Only initial-test generation opts into profile-driven normal lifecycles.
        if (!oneDeviation || referencesConnectionAction(scenario)) {
            return List.copyOf(modes);
        }
        TLSProfile tester = profiles.getTester();
        TLSProfile target = profiles.getTarget();
        TLSProfile client = tester.getTlsRole() == TLSRole.Client ? tester : target;
        TLSProfile server = tester.getTlsRole() == TLSRole.Server ? tester : target;
        if (client.getTlsRole() != TLSRole.Client || server.getTlsRole() != TLSRole.Server) {
            throw new IllegalArgumentException("Lifecycle search requires one Client and one Server profile");
        }
        // One ticket enables TLS 1.3 resumption; a second budgeted ticket may
        // be sent on the resumed TLS 1.2 path in the CVE profile.
        if (hasResumptionTicketBudget(client)
                && hasResumptionTicketBudget(server)
                && offersVersion(client, "TLS-13") && offersVersion(server, "TLS-13")
                && enabled(client, "SessionTicket") && enabled(server, "SessionTicket")) {
            modes.add(LifecycleSearchMode.RESUME_V3);
            // Keep the ordinary resumption search intact. A second call can
            // reserve its three raw results for an HRR-following deviation
            // when the profile actually permits a different retry group.
            if (tester.getTlsRole() == TLSRole.Client
                    && hasHrrKeyShareMismatch(client, server)) {
                modes.add(LifecycleSearchMode.RESUME_V3_AFTER_HRR);
            }
        }
        if (enabled(client, "resumption2") || enabled(server, "resumption2")) {
            modes.add(LifecycleSearchMode.RESUME_V2);
        }
        if (enabled(client, "reconnectFull") || enabled(server, "reconnectFull")) {
            modes.add(LifecycleSearchMode.FULL_RECONNECT);
        }
        if (enabled(client, "renegotiation") || enabled(server, "renegotiation")) {
            modes.add(LifecycleSearchMode.RENEGOTIATE_V2);
        }
        return List.copyOf(modes);
    }

    private static boolean hasResumptionTicketBudget(TLSProfile profile) {
        List<UserTerm> values = profile.getRawFields().get("newSessionTicketCount");
        if (values == null) {
            return false;
        }
        List<UserTerm> normalized = TLSProfileValueNormalizer.toMaudeTerms(
                "newSessionTicketCount", values);
        return normalized.size() == 1
                && ("1".equals(normalized.get(0).source())
                    || "2".equals(normalized.get(0).source()));
    }

    private static boolean offersVersion(TLSProfile profile, String version) {
        String field = profile.getRawFields().containsKey("SupportedVersions")
                ? "SupportedVersions" : "Version";
        List<UserTerm> values = profile.getRawFields().get(field);
        return values != null && TLSProfileValueNormalizer.toMaudeTerms(field, values).stream()
                .anyMatch(value -> version.equals(value.source()));
    }

    private static boolean hasHrrKeyShareMismatch(TLSProfile client, TLSProfile server) {
        Set<String> shares = values(client, "KeyShares");
        Set<String> clientGroups = values(client, "SupportedGroups");
        Set<String> serverGroups = values(server, "SupportedGroups");
        if (shares.isEmpty() || clientGroups.isEmpty() || serverGroups.isEmpty()
                || !clientGroups.containsAll(shares)) {
            return false;
        }
        return shares.stream().noneMatch(serverGroups::contains)
                && clientGroups.stream().anyMatch(serverGroups::contains);
    }

    private static Set<String> values(TLSProfile profile, String field) {
        List<UserTerm> values = profile.getRawFields().get(field);
        if (values == null) {
            return Set.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (UserTerm value : TLSProfileValueNormalizer.toMaudeTerms(field, values)) {
            normalized.add(value.source());
        }
        return normalized;
    }

    private static boolean enabled(TLSProfile profile, String name) {
        List<UserTerm> values = profile.getRawFields().get(name);
        return values != null && TLSProfileValueNormalizer.toMaudeTerms(name, values).stream()
                .anyMatch(value -> "true".equals(value.source()));
    }

    static boolean referencesConnectionAction(ScenarioSpec scenario) {
        Map<String, ActionExpression> actions = new LinkedHashMap<>();
        for (ScenarioSpec.PropositionDeclaration declaration : scenario.getPropositionDeclarations()) {
            if (declaration instanceof ScenarioSpec.ActionPropositionDeclaration action) {
                actions.put(action.name(), action.expression());
            }
        }
        Set<String> references = new LinkedHashSet<>();
        if (collectReferences(scenario.getCurrentScenarioProperty(), references)) {
            return true;
        }
        for (String reference : references) {
            if (containsConnectionRule(actions.get(reference))) {
                return true;
            }
        }
        return false;
    }

    private static boolean collectReferences(ScenarioExpression expression, Set<String> references) {
        if (expression instanceof ScenarioExpression.Reference reference) {
            references.add(reference.name());
            return false;
        }
        if (expression instanceof ScenarioExpression.Step step) {
            return collectStep(step.expression(), references);
        }
        if (expression instanceof ScenarioExpression.Star star) {
            return collectReferences(star.expression(), references);
        }
        if (expression instanceof ScenarioExpression.Sequence sequence) {
            return collectReferences(sequence.left(), references)
                    | collectReferences(sequence.right(), references);
        }
        if (expression instanceof ScenarioExpression.Choice choice) {
            return collectReferences(choice.left(), references)
                    | collectReferences(choice.right(), references);
        }
        if (expression instanceof ScenarioExpression.RawMaude raw) {
            return containsConnectionRule(raw.text());
        }
        return false;
    }

    private static boolean collectStep(StepExpression step, Set<String> references) {
        if (step instanceof StepExpression.Reference reference) {
            references.add(reference.name());
            return false;
        }
        if (step instanceof StepExpression.Action action) {
            return containsConnectionRule(action.expression());
        }
        if (step instanceof StepExpression.Not not) {
            return collectStep(not.expression(), references);
        }
        if (step instanceof StepExpression.Binary binary) {
            return collectStep(binary.left(), references)
                    | collectStep(binary.right(), references);
        }
        return false;
    }

    private static boolean containsConnectionRule(ActionExpression expression) {
        if (expression instanceof ActionExpression.Atom atom) {
            return "ruleLabel".equals(atom.field())
                    && CONNECTION_RULES.contains(atom.value().source());
        }
        if (expression instanceof ActionExpression.Binary binary) {
            return containsConnectionRule(binary.left())
                    | containsConnectionRule(binary.right());
        }
        if (expression instanceof ActionExpression.Not not) {
            return containsConnectionRule(not.expression());
        }
        if (expression instanceof ActionExpression.RawMaude raw) {
            return containsConnectionRule(raw.text());
        }
        return false;
    }

    private static boolean containsConnectionRule(String raw) {
        for (String label : CONNECTION_RULES) {
            if (raw.matches("(?s).*\\b" + label + "\\b.*")) {
                return true;
            }
        }
        return false;
    }
}
