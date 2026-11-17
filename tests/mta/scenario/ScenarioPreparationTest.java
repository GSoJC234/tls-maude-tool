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
            Files.writeString(scenario, "close(N1 . CI);\n");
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
                    || !source.contains("session.exit();")) {
                throw new AssertionError("Prepared Java does not match the runtime test: " + source);
            }
        } finally {
            Files.deleteIfExists(scenario);
        }
    }
}
