package mta.scenario;

import java.nio.file.Files;
import java.nio.file.Path;

/** Generation must verify Java without opening the target or reading runtime credentials. */
public final class ScenarioPreparationTest {
    private ScenarioPreparationTest() {
    }

    public static void main(String[] args) throws Exception {
        Path scenario = Files.createTempFile("scenario-preparation-", ".tester_scenario");
        try {
            Files.writeString(scenario, "connect(N2 . SI);\n");
            ScenarioRunner runner = new ScenarioRunner(
                    scenario,
                    "client",
                    "127.0.0.1",
                    1,
                    "/nonexistent/ca.pem",
                    "/nonexistent/cert.pem",
                    "/nonexistent/key.pem",
                    Path.of("/nonexistent/tls-attacker.xml"),
                    Path.of("/nonexistent/output"));

            String source = runner.prepareJavaTestCase();
            if (!source.contains("public class ScenarioTest")
                    || !source.contains("session.execute();")
                    || !source.contains("session.exit();")
                    || source.contains("session.appendHttpProbe(")) {
                throw new AssertionError("Prepared Java does not match the runtime test: " + source);
            }

            String probeSource = runner.withHttpProbe("N2 . SI").prepareJavaTestCase();
            int connectAt = probeSource.indexOf("session.connect(\"N2 . SI\"");
            int probeAt = probeSource.indexOf("session.appendHttpProbe(\"N2 . SI\")");
            int executeAt = probeSource.indexOf("session.execute();");
            if (connectAt < 0 || probeAt <= connectAt || executeAt <= probeAt) {
                throw new AssertionError("HTTP probe is not opt-in after Scen: " + probeSource);
            }
            Files.writeString(scenario, "connect(N2 . SI);\nclose(N2 . SI);\n");
            ScenarioRunner closedConnection = new ScenarioRunner(
                    scenario, "client", "127.0.0.1", 1,
                    "/nonexistent/ca.pem", "/nonexistent/cert.pem", "/nonexistent/key.pem",
                    Path.of("/nonexistent/tls-attacker.xml"),
                    Path.of("/nonexistent/output"));
            try {
                closedConnection.withHttpProbe("N2 . SI").prepareJavaTestCase();
                throw new AssertionError("HTTP probe was accepted after the connection closed");
            } catch (IllegalArgumentException expected) {
                if (!expected.getMessage().contains("open client connection")) {
                    throw expected;
                }
            }
        } finally {
            Files.deleteIfExists(scenario);
        }
    }
}
