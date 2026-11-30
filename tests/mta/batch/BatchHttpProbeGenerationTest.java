package mta.batch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mta.main.Main;
import mta.scenario.ScenarioRunner;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.HexFormat;

/** A batch probe must identify exactly the Java source prepared by --run. */
public final class BatchHttpProbeGenerationTest {
    private BatchHttpProbeGenerationTest() { }

    public static void main(String[] args) throws Exception {
        Path temporary = Files.createTempDirectory("batch-http-probe-");
        Path deviation = temporary.resolve("deviation.dsl");
        Path scenario = temporary.resolve("scenario.dsl");
        Path values = temporary.resolve("valuedomain.dsl");
        Path maude = temporary.resolve("fake-maude.sh");
        Files.writeString(deviation, """
                BehaviorDeviationSpecification:
                  - BehaviorId: deviation1
                    Parameters: $msgType : TLSMsgType
                    Conditions: event = send and ruleMsgType = $msgType
                    Modifications: skip()
                """);
        Files.writeString(scenario, """
                StateProposition [targetServerError]: server.state = error
                ActionProposition [deviation1]: ruleLabel = deviation1
                ScenarioProperty:
                  anyStep* ;
                  deviation1 ;
                  anyStep* ;
                  targetServerError
                """);
        Files.writeString(values, """
                ValueDomains:
                  TLSMsgType: [client_hello]
                Instances:
                  deviation1:
                    - msgType: client_hello
                """);
        Files.writeString(maude, """
                #!/bin/sh
                cat >/dev/null
                printf 'result PreList{Scen}: (connect(N2 . SI))(nil).Scen\\n'
                """);
        Files.setPosixFilePermissions(maude, PosixFilePermissions.fromString("rwx------"));
        Path profile = Path.of("tests/fixtures/benchmarks/patterns-spec-violations/new-bug9/tlsprofile.dsl");
        Path output = temporary.resolve("with-probe");
        Main.main(new String[] {"--generate-batch", profile.toString(), deviation.toString(),
                scenario.toString(), output.toString(), "--value-domain", values.toString(),
                "--maude", maude.toString(), "--http-probe-alias", "N2 . SI"});
        JsonNode manifest = new ObjectMapper().readTree(output.resolve("batch-manifest.json").toFile());
        JsonNode invocation = manifest.path("invocations").get(0);
        JsonNode test = invocation.path("tests").get(0);
        if (!"N2 . SI".equals(manifest.path("http_probe_alias").asText())
                || !"generated".equals(invocation.path("status").asText())) {
            throw new AssertionError("Probe generation failed: " + manifest);
        }
        Path scen = Path.of(test.path("scen").asText());
        Path concreteDeviation = Path.of(invocation.path("directory").asText(), "deviation.dsl");
        String source = Files.readString(Path.of(test.path("java_source").asText()));
        String runtimeSource = new ScenarioRunner(scen, "client", "127.0.0.1", 4433,
                null, null, null,
                Path.of("resources/tls-attacker/default_config.xml").toAbsolutePath().normalize(),
                scen.getParent(), profile, profile, concreteDeviation, null)
                .withHttpProbe("N2 . SI").prepareJavaTestCase();
        String profileHash = sha256(Files.readString(profile));
        if (!source.equals(runtimeSource)
                || !sha256(source).equals(test.path("java_source_sha256").asText())
                || !sha256(profileHash + "\n" + source).equals(test.path("fingerprint").asText())
                || !source.contains("session.appendHttpProbe(\"N2 . SI\")")) {
            throw new AssertionError("Batch Java, runtime Java, or manifest fingerprint differs");
        }

        Path withoutProbe = temporary.resolve("without-probe");
        new BatchScenarioGenerator().generate(profile, deviation, scenario, values,
                withoutProbe, maude.toString(), 3);
        JsonNode defaultManifest = new ObjectMapper().readTree(
                withoutProbe.resolve("batch-manifest.json").toFile());
        JsonNode defaultTest = defaultManifest.at("/invocations/0/tests/0");
        if (defaultManifest.has("http_probe_alias")
                || defaultTest.has("java_source_sha256")
                || Files.readString(Path.of(defaultTest.path("java_source").asText()))
                        .contains("session.appendHttpProbe(")
                || test.path("fingerprint").asText().equals(defaultTest.path("fingerprint").asText())) {
            throw new AssertionError("Default initial batch unexpectedly inherited the HTTP probe");
        }
    }

    private static String sha256(String source) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(source.getBytes(StandardCharsets.UTF_8)));
    }
}
