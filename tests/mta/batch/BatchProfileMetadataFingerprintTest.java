package mta.batch;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import mta.user.common.UserTerm;
import mta.user.profile.TLSProfileLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/** Dockerfile build provenance must not change the identity of a generated Java test. */
public final class BatchProfileMetadataFingerprintTest {
    private BatchProfileMetadataFingerprintTest() { }

    public static void main(String[] args) throws Exception {
        if (args.length != 0 && args.length != 2) {
            throw new IllegalArgumentException("Expected optional old and new tlsprofile.dsl paths");
        }
        String original = Files.readString(args.length == 0
                ? Path.of("tests/fixtures/papers/proinspector/table1-1/tlsprofile.dsl")
                : Path.of(args[0]));
        String withDockerfile = args.length == 0
                ? insertAfter(original, "    LibraryPath: ",
                        "    DockerfilePath: \"docker/example/DockerFile\"\n")
                : Files.readString(Path.of(args[1]));
        int metadataStart = withDockerfile.indexOf("    DockerfilePath: \"");
        int metadataEnd = metadataStart < 0 ? -1 : withDockerfile.indexOf('\n', metadataStart);
        if (metadataEnd < 0 || !original.equals(withDockerfile.substring(0, metadataStart)
                + withDockerfile.substring(metadataEnd + 1))) {
            throw new AssertionError("Profile pair must differ by one DockerfilePath line");
        }

        List<UserTerm> path = new TLSProfileLoader().loadTLSProfilesFromString(withDockerfile)
                .getTarget().getRawFields().get("DockerfilePath");
        if (path == null || path.size() != 1
                || !(path.get(0) instanceof UserTerm.StringLiteral literal)
                || literal.value().isBlank()) {
            throw new AssertionError("DockerfilePath was not retained as target metadata");
        }
        expectInvalid(insertAfter(original, "  tester:",
                "    DockerfilePath: \"docker/example/DockerFile\"\n"));
        expectInvalid(withDockerfile.substring(0, metadataStart)
                + "    DockerfilePath: \"\"\n" + withDockerfile.substring(metadataEnd + 1));

        Path workspace = Files.createTempDirectory("batch-profile-metadata-");
        Path profile = workspace.resolve("tlsprofile.dsl");
        Path maude = workspace.resolve("fake-maude.sh");
        Files.writeString(maude, "#!/bin/sh\ncat >/dev/null\n"
                + "printf 'result PreList{Scen}: (close(N1 . CI))(nil).Scen\\n'\n");
        Files.setPosixFilePermissions(maude, PosixFilePermissions.fromString("rwx------"));

        Generated before = generate(workspace, profile, original, maude, "before");
        Generated after = generate(workspace, profile, withDockerfile, maude, "after");
        if (!before.id().equals(after.id())
                || !before.fingerprint().equals(after.fingerprint())
                || !before.source().equals(after.source())) {
            throw new AssertionError("DockerfilePath changed the Java test ID, fingerprint, or source");
        }
        if (!before.profileHash().equals(sha256(original))
                || !after.profileHash().equals(sha256(withDockerfile))
                || before.profileHash().equals(after.profileHash())) {
            throw new AssertionError("Manifest must retain each raw profile hash");
        }
        if (!before.fingerprint().equals(sha256(before.profileHash() + "\n" + before.source()))) {
            throw new AssertionError("The preexisting profile fingerprint changed");
        }

        Generated withComment = generate(workspace, profile,
                "// identity-preserving comment check\n" + withDockerfile, maude, "with-comment");
        if (!before.id().equals(withComment.id())
                || !before.source().equals(withComment.source())
                || before.fingerprint().equals(withComment.fingerprint())) {
            throw new AssertionError("Unrelated profile bytes must remain in fingerprint identity");
        }
    }

    private static Generated generate(Path workspace, Path profile, String content,
                                      Path maude, String label) throws Exception {
        Files.writeString(profile, content);
        Path fixture = Path.of("tests/fixtures/papers/proinspector/table1-1");
        BatchScenarioGenerator.Result result = new BatchScenarioGenerator().generate(
                profile, fixture.resolve("deviation.dsl"), fixture.resolve("scenario.dsl"),
                null, workspace.resolve(label), maude.toString(), 3);
        JsonNode manifest = new ObjectMapper().readTree(result.manifestPath().toFile());
        JsonNode test = manifest.at("/invocations/0/tests/0");
        if (result.errorCount() != 0 || test.isMissingNode()) {
            throw new AssertionError("Expected one generated Java test: " + manifest);
        }
        return new Generated(test.path("id").asText(), test.path("fingerprint").asText(),
                Files.readString(Path.of(test.path("java_source").asText())),
                manifest.at("/inputs/tlsprofile").asText());
    }

    private static String insertAfter(String source, String marker, String addition) {
        int start = source.indexOf(marker);
        int end = start < 0 ? -1 : source.indexOf('\n', start);
        if (end < 0) {
            throw new AssertionError("Missing profile insertion point: " + marker);
        }
        return source.substring(0, end + 1) + addition + source.substring(end + 1);
    }

    private static void expectInvalid(String profile) {
        try {
            new TLSProfileLoader().loadTLSProfilesFromString(profile);
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected invalid DockerfilePath metadata");
    }

    private static String sha256(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }

    private record Generated(String id, String fingerprint, String source, String profileHash) { }
}
