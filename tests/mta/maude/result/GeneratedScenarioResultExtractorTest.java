package mta.maude.result;

import java.util.List;

/** Maude may omit parentheses around a one-statement PreList element. */
public final class GeneratedScenarioResultExtractorTest {
    private GeneratedScenarioResultExtractorTest() { }

    public static void main(String[] args) {
        String output = "result PreList{Scen}: connect(N2 . SI) "
                + "(connect(N2 . SI) ; (v[0] := recv(N2 . SI)) ; "
                + "assertEqual(c[fatal], getAlertLevel(v[0]))) (nil).Scen\nBye.\n";
        List<String> scenarios = new GeneratedScenarioResultExtractor()
                .extractRawTesterScenarios(output);
        if (scenarios.size() != 2
                || !"connect(N2 . SI) ;".equals(scenarios.get(0))
                || !scenarios.get(1).contains("assertEqual(c[fatal]")) {
            throw new AssertionError("PreList elements changed: " + scenarios);
        }
    }
}
