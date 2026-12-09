package mta.batch;

import mta.user.behavior.BehaviorDeviationSpecification;
import mta.user.behavior.BehaviorModificationSpec;
import mta.user.behavior.BehaviorSpec;
import mta.user.common.ActionExpression;
import mta.user.common.ScenarioExpression;
import mta.user.common.StateExpression;
import mta.user.common.StepExpression;
import mta.user.common.UserTerm;
import mta.user.scenario.ScenarioSpec;
import mta.user.profile.TLSRole;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The fixed P1-P5 template has one selected behavior and one deviation step per search. */
final class InitialPatternTemplate {
    private static final Map<String, String> PATTERNS = patterns();
    // These kinds have an executable Java projection and wire-level check.
    // A sort-correct Maude term alone is insufficient for admission here.
    private static final Set<String> EXECUTABLE_INJECTION_TYPES = Set.of(
            "tls-12-finished", "tls-13-finished", "tls-12-certificate-request",
            "tls-12-client-hello", "tls-12-certificate-verify");

    private InitialPatternTemplate() { }

    static String patternFor(String behaviorId) {
        return PATTERNS.get(behaviorId);
    }

    static Map<String, Integer> emptyCoverage() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        PATTERNS.values().forEach(pattern -> counts.put(pattern, 0));
        return counts;
    }

    /** Concretize the generic source template for the endpoint the tester owns. */
    static void specializeForTester(BehaviorSpec behavior, TLSRole testerRole) {
        if (testerRole == null) {
            throw invalid("tester TLSRole is required");
        }
        String node = testerRole == TLSRole.Client ? "client" : "server";
        if ("injectMessage".equals(behavior.getBehaviorId())) {
            if (!(behavior.getModificationSpecs().get(0) instanceof BehaviorModificationSpec.Inject inject)
                    || !EXECUTABLE_INJECTION_TYPES.contains(inject.messageType().source())) {
                throw invalid("P5 message type is not yet executable: "
                        + behavior.getModificationSpecs().get(0));
            }
            // The source DSL intentionally names both endpoint rules; one
            // concrete Maude call may only inject from its tester endpoint.
            behavior.setActionCondition(new ActionExpression.Atom("ruleLabel",
                    new UserTerm.Atom(testerRole == TLSRole.Client ? "injectClient" : "injectServer")));
            return;
        }
        behavior.setActionCondition(new ActionExpression.Binary(ActionExpression.Operator.AND,
                behavior.getActionCondition(),
                new ActionExpression.Atom("node", new UserTerm.Atom(node))));
    }

    static void validate(BehaviorDeviationSpecification deviations, ScenarioSpec scenario) {
        Set<String> actualIds = new LinkedHashSet<>();
        for (BehaviorSpec behavior : deviations.getBehaviorSpecs()) {
            if (!actualIds.add(behavior.getBehaviorId())) {
                throw invalid("duplicate BehaviorId " + behavior.getBehaviorId());
            }
            if (behavior.getModificationSpecs().size() != 1) {
                throw invalid(behavior.getBehaviorId() + " must have one initial modification");
            }
            BehaviorModificationSpec modification = behavior.getModificationSpecs().get(0);
            boolean correctOperation = switch (behavior.getBehaviorId()) {
                case "addUnexpectedExtension" -> modification instanceof BehaviorModificationSpec.AddMessage;
                case "removeNecessaryExtension" -> modification instanceof BehaviorModificationSpec.RemoveMessage;
                case "changeMessageFieldValues" -> modification instanceof BehaviorModificationSpec.SetMessage;
                case "skipExpectedMessage" -> modification instanceof BehaviorModificationSpec.Skip;
                case "injectMessage" -> modification instanceof BehaviorModificationSpec.Inject;
                default -> false;
            };
            if (!correctOperation) {
                throw invalid(behavior.getBehaviorId() + " has the wrong P1-P5 operation");
            }
            if ("injectMessage".equals(behavior.getBehaviorId())
                    && !ruleLabels(behavior.getActionCondition()).equals(
                            Set.of("injectClient", "injectServer"))) {
                throw invalid("P5 source condition must select both endpoint injection rules");
            }
        }
        if (!actualIds.equals(PATTERNS.keySet())) {
            throw invalid("expected exactly P1-P5 BehaviorIds " + PATTERNS.keySet()
                    + ", found " + actualIds);
        }

        ActionExpression deviationsAction = null;
        ActionExpression alertAction = null;
        StateExpression errorState = null;
        for (ScenarioSpec.PropositionDeclaration declaration : scenario.getPropositionDeclarations()) {
            if (declaration instanceof ScenarioSpec.ActionPropositionDeclaration action) {
                if ("deviationPatterns".equals(action.name())) {
                    deviationsAction = action.expression();
                } else if ("targetAlertProcessed".equals(action.name())) {
                    alertAction = action.expression();
                }
            } else if (declaration instanceof ScenarioSpec.StatePropositionDeclaration state
                    && "targetError".equals(state.name())) {
                errorState = state.expression();
            }
        }
        if (deviationsAction == null || !ruleLabels(deviationsAction).equals(PATTERNS.keySet())) {
            throw invalid("deviationPatterns must select exactly the five P1-P5 BehaviorIds");
        }
        if (alertAction == null || !ruleLabels(alertAction).equals(
                Set.of("processClientAlertAndClose", "processServerAlertAndClose"))) {
            throw invalid("targetAlertProcessed must cover both target alert directions");
        }
        if (!(errorState instanceof StateExpression.Atom atom)
                || !"target".equals(atom.object().source())
                || !"state".equals(atom.attribute())
                || !"error".equals(atom.value().source())) {
            throw invalid("targetError must be target.state = error");
        }

        List<ScenarioExpression> steps = new ArrayList<>();
        flatten(scenario.getCurrentScenarioProperty(), steps);
        if (steps.size() != 5 || !anyStar(steps.get(0))
                || !reference(steps.get(1), "deviationPatterns")
                || !anyStar(steps.get(2))
                || !reference(steps.get(3), "targetError")
                || !reference(steps.get(4), "targetAlertProcessed")) {
            throw invalid("ScenarioProperty must be anyStep* ; deviationPatterns ; "
                    + "anyStep* ; targetError ; targetAlertProcessed");
        }
    }

    private static void flatten(ScenarioExpression expression, List<ScenarioExpression> steps) {
        if (expression instanceof ScenarioExpression.Sequence sequence) {
            flatten(sequence.left(), steps);
            flatten(sequence.right(), steps);
        } else {
            steps.add(expression);
        }
    }

    private static boolean anyStar(ScenarioExpression expression) {
        return expression instanceof ScenarioExpression.Star star
                && star.expression() instanceof ScenarioExpression.Step step
                && step.expression() instanceof StepExpression.AnyStep;
    }

    private static boolean reference(ScenarioExpression expression, String expected) {
        return expression instanceof ScenarioExpression.Step step
                && step.expression() instanceof StepExpression.Reference reference
                && expected.equals(reference.name());
    }

    private static Set<String> ruleLabels(ActionExpression expression) {
        if (expression instanceof ActionExpression.Atom atom
                && ("label".equals(atom.field()) || "ruleLabel".equals(atom.field()))
                && atom.value() instanceof UserTerm.Atom name) {
            return Set.of(name.text());
        }
        if (expression instanceof ActionExpression.Binary binary
                && binary.operator() == ActionExpression.Operator.OR) {
            Set<String> labels = new LinkedHashSet<>(ruleLabels(binary.left()));
            labels.addAll(ruleLabels(binary.right()));
            return labels;
        }
        throw invalid("pattern and alert selectors must be ORs of rule labels");
    }

    private static Map<String, String> patterns() {
        Map<String, String> patterns = new LinkedHashMap<>();
        patterns.put("addUnexpectedExtension", "P1");
        patterns.put("removeNecessaryExtension", "P2");
        patterns.put("changeMessageFieldValues", "P3");
        patterns.put("skipExpectedMessage", "P4");
        patterns.put("injectMessage", "P5");
        return Collections.unmodifiableMap(patterns);
    }

    private static IllegalArgumentException invalid(String detail) {
        return new IllegalArgumentException("Invalid fixed initial P1-P5 template: " + detail);
    }
}
