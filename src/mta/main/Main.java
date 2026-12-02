package mta.main;

import mta.batch.BatchScenarioGenerator;
import mta.maude.MaudeRunner;
import mta.maude.MaudeRunManifest;
import mta.maude.module.GeneratedTestModuleRenderer;
import mta.maude.module.GeneratedTestModuleSpec;
import mta.maude.module.UserScenarioModuleBuilder;
import mta.maude.result.GeneratedScenarioResultExtractor;
import mta.scenario.ScenarioRunner;
import mta.user.exploitability.ExploitabilityDerivationException;
import mta.user.exploitability.ExploitabilityDerivationResult;
import mta.user.exploitability.ExploitabilityDeriver;
import mta.user.followup.FollowupDslGenerator;
import mta.user.followup.FollowupDslComposer;
import mta.visualizer.VisualizerConnector;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Main {

    private static final String CONFIG_BASE_PATH = "resources/mta.config";
    private static final String DEFAULT_MAUDE_EXECUTABLE = "maude/maude/maude-3.5.1/maude";
    private static final String DEFAULT_USER_OUTPUT_DIR = "generated/user-scenario";

    public static void main(String[] args) {
        if (args.length == 0 || args[0].trim().isEmpty()) {
            System.err.println("Usage: --generate [options] | --generate-user [options]"
                    + " | --generate-batch [options]"
                    + " | --extend-followup [request.json] [output dir]"
                    + " | --compose-followup [request.json] [output dir]"
                    + " | --derive-exploitability [options] | --run [options] | --visual [options]");
            System.exit(1);
        }

        String mode = args[0];
        switch (mode) {
            case "--generate" ->  generateScenario(args);
            case "--generate-user" -> generateUserScenario(args);
            case "--generate-batch" -> generateBatchScenario(args);
            case "--extend-followup" -> extendFollowup(args);
            case "--compose-followup" -> composeFollowup(args);
            case "--derive-exploitability" -> deriveExploitability(args);
            case "--run" ->  runScenario(args);
            case "--visual" -> runVisualizer(args);
            default -> {
                System.err.println("Unknown mode: " + mode);
                System.exit(1);
            }
        }

    }

    private static void extendFollowup(String[] args) {
        if (args.length != 3) {
            System.err.println("Usage: --extend-followup [request.json] [output dir]");
            System.exit(2);
        }
        try {
            Path manifest = new FollowupDslGenerator().generate(
                    Path.of(args[1]), Path.of(args[2]));
            System.out.println("EXTEND_FOLLOWUP\tSUCCESS\t" + manifest);
        } catch (IllegalArgumentException | IOException error) {
            System.err.println("EXTEND_FOLLOWUP\tFAILED\t"
                    + diagnosticText(error.getMessage()));
            System.exit(2);
        }
    }

    private static void composeFollowup(String[] args) {
        if (args.length != 3) {
            System.err.println("Usage: --compose-followup [request.json] [output dir]");
            System.exit(2);
        }
        try {
            Path manifest = new FollowupDslComposer().compose(
                    Path.of(args[1]), Path.of(args[2]));
            System.out.println("COMPOSE_FOLLOWUP\tSUCCESS\t" + manifest);
        } catch (IllegalArgumentException | IOException error) {
            System.err.println("COMPOSE_FOLLOWUP\tFAILED\t"
                    + diagnosticText(error.getMessage()));
            System.exit(2);
        }
    }

    private static void deriveExploitability(String[] args) {
        try {
            DeriveExploitabilityOptions options = parseDeriveExploitabilityOptions(args);
            ExploitabilityDerivationResult result = new ExploitabilityDeriver().derive(
                    options.profilePath(),
                    options.deviationPath(),
                    options.scenarioPath(),
                    options.outputDirectory(),
                    options.valueDomainPath());
            System.out.println("DERIVE_EXPLOITABILITY\tSUCCESS\tgenerated\t"
                    + result.outputDirectory());
            System.out.println("   Derived mutations : " + result.mutationCount());
            System.out.println("   Derived acceptance stages : " + result.acceptanceCount());
            for (Path outputFile : result.outputFiles()) {
                System.out.println("   Output file : " + outputFile);
            }
        } catch (ExploitabilityDerivationException e) {
            System.err.println("DERIVE_EXPLOITABILITY\t"
                    + e.kind().name()
                    + "\t"
                    + e.reasonCode()
                    + "\t"
                    + diagnosticText(e.getMessage()));
            System.exit(e.exitCode());
        } catch (IllegalArgumentException e) {
            System.err.println("DERIVE_EXPLOITABILITY\tINVALID\tinvalid_arguments\t"
                    + diagnosticText(e.getMessage()));
            System.exit(2);
        } catch (RuntimeException e) {
            System.err.println("DERIVE_EXPLOITABILITY\tFAILED\tinternal_failure\t"
                    + diagnosticText(e.getMessage()));
            System.exit(4);
        }
    }

    private static DeriveExploitabilityOptions parseDeriveExploitabilityOptions(String[] args) {
        if (args.length < 5) {
            throw new IllegalArgumentException("Usage: --derive-exploitability "
                    + "[tls profile path] [deviation spec path] [scenario spec path] [output dir] "
                    + "[--value-domain path]");
        }
        Path valueDomainPath = null;
        int index = 5;
        while (index < args.length) {
            String argument = args[index];
            if ("--value-domain".equals(argument)) {
                if (valueDomainPath != null) {
                    throw new IllegalArgumentException("--value-domain may be provided only once");
                }
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("--value-domain requires a valuedomain DSL path");
                }
                valueDomainPath = Path.of(args[index + 1]);
                index += 2;
                continue;
            }
            throw new IllegalArgumentException("Unknown --derive-exploitability option: " + argument);
        }
        return new DeriveExploitabilityOptions(
                Path.of(args[1]),
                Path.of(args[2]),
                Path.of(args[3]),
                Path.of(args[4]),
                valueDomainPath);
    }

    private static String diagnosticText(String message) {
        if (message == null || message.isBlank()) {
            return "no diagnostic message";
        }
        return message.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
    }

    private record DeriveExploitabilityOptions(Path profilePath,
                                               Path deviationPath,
                                               Path scenarioPath,
                                               Path outputDirectory,
                                               Path valueDomainPath) {
    }

    private static void generateScenario(String[] args) {
        if (isUserGenerateArguments(args)) {
            generateUserScenario(args);
            return;
        }
        if (args.length < 6) {
            System.err.println("Usage:");
            System.err.println("  --generate [tls profile path] [deviation spec path|--no-deviation] [scenario spec path] [output dir?] [maude executable path?] [--value-domain path?]");
            System.err.println("  --generate [maude executable path] [module path] [requirement TLS version] [requirement index] [output file directory]");
            System.exit(1);
        }

        String maudePath = args[1];
        String modulePath = args[2];
        int requirementTLSVersion = Integer.parseInt(args[3]);
        int requirementIdx = Integer.parseInt(args[4]);
        String outputDir = args[5];

        System.out.println("   Maude analysis:");
        System.out.println("   Maude executable path : " + maudePath);
        System.out.println("   Maude module path : " + modulePath);
        System.out.println("   Requirement TLS version(2, 3) : " + requirementTLSVersion);
        System.out.println("   Requirement index : " + requirementIdx);
        System.out.println("   Output directory: " + outputDir);

        MaudeRunner maudeRunner = new MaudeRunner(maudePath);
        maudeRunner.execute(Path.of(modulePath), requirementIdx, requirementTLSVersion, Path.of(outputDir));
    }

    private static boolean isUserGenerateArguments(String[] args) {
        return args.length >= 4
                && Files.exists(Path.of(args[1]))
                && ("--no-deviation".equals(args[2]) || Files.exists(Path.of(args[2])))
                && Files.exists(Path.of(args[3]));
    }

    private static void generateUserScenario(String[] args) {
        if (args.length < 4) {
            System.err.println("Usage: --generate-user [tls profile path] [deviation spec path|--no-deviation] [scenario spec path] [output dir?] [maude executable path?] [--value-domain path?] [--max-results positive-integer?]");
            System.exit(1);
        }

        Path profilePath = Path.of(args[1]);
        Path behaviorPath = "--no-deviation".equals(args[2]) ? null : Path.of(args[2]);
        Path scenarioPath = Path.of(args[3]);
        GenerateUserOptions options = parseGenerateUserOptions(args);

        UserScenarioModuleBuilder builder = new UserScenarioModuleBuilder();
        GeneratedTestModuleSpec spec = options.valueDomainPath() == null
                ? builder.fromFiles(profilePath, behaviorPath, scenarioPath)
                : builder.fromFiles(profilePath, behaviorPath, scenarioPath, options.valueDomainPath());
        GeneratedTestModuleRenderer renderer = new GeneratedTestModuleRenderer();
        MaudeRunManifest manifest = spec.toRunManifest();
        manifest.setMaxResults(options.maxResults());

        Path modulePath = options.outputDir().resolve("generated-scenario.maude");
        Path commandPath = options.outputDir().resolve("reduction-command.maude");
        Path logPath = options.outputDir().resolve("maude.log");

        try {
            Files.createDirectories(options.outputDir());
            Files.writeString(modulePath, renderer.render(spec));
            Files.writeString(commandPath, manifest.toReductionCommand() + System.lineSeparator());
        } catch (IOException e) {
            throw new RuntimeException("Failed to write generated user scenario module under "
                    + options.outputDir(), e);
        }

        System.out.println("   User Maude analysis:");
        System.out.println("   TLS profile path : " + profilePath);
        System.out.println("   Deviation spec path : " + (behaviorPath == null ? "(none)" : behaviorPath));
        if (options.valueDomainPath() != null) {
            System.out.println("   Value domain path : " + options.valueDomainPath());
        }
        System.out.println("   Scenario spec path : " + scenarioPath);
        System.out.println("   Maude executable path : " + options.maudePath());
        System.out.println("   Generated module path : " + modulePath);
        System.out.println("   Reduction command path : " + commandPath);
        System.out.println("   Output log path : " + logPath);

        MaudeRunner maudeRunner = new MaudeRunner(options.maudePath());
        maudeRunner.execute(modulePath, spec.getModuleName(), manifest, logPath);

        GeneratedScenarioResultExtractor extractor = new GeneratedScenarioResultExtractor();
        List<Path> testerScenarioPaths = extractor.extractTesterScenarioFiles(logPath, options.outputDir());
        System.out.println("   Generated tester scenario files : " + testerScenarioPaths.size());
        for (Path testerScenarioPath : testerScenarioPaths) {
            System.out.println("     " + testerScenarioPath);
        }
    }

    private static void generateBatchScenario(String[] args) {
        if (args.length < 5) {
            throw new IllegalArgumentException("Usage: --generate-batch [tlsprofile.dsl] "
                    + "[deviation.dsl|--no-deviation] [scenario.dsl] [output directory] "
                    + "[--value-domain valuedomain.dsl] [--maude executable] [--max-results count] "
                    + "[--eligibility-result TLS-Library-check.json] [--one-deviation true|false] "
                    + "[--maude-timeout-seconds count] [--max-normal-steps-per-star count] "
                    + "[--pattern-step-bound P5=count|P2@resume_v3=count] "
                    + "[--http-probe-alias connection-alias]");
        }
        Path profile = Path.of(args[1]);
        Path deviation = "--no-deviation".equals(args[2]) ? null : Path.of(args[2]);
        Path scenario = Path.of(args[3]);
        Path output = Path.of(args[4]);
        Path valueDomain = null;
        Path eligibilityResult = null;
        String maude = DEFAULT_MAUDE_EXECUTABLE;
        int maxResults = 3;
        boolean oneDeviation = false;
        int maudeTimeoutSeconds = 120;
        Integer maxNormalStepsPerStar = null;
        Map<String, Integer> patternStepBounds = new LinkedHashMap<>();
        String httpProbeAlias = null;
        for (int index = 5; index < args.length; index += 2) {
            if (index + 1 >= args.length) {
                throw new IllegalArgumentException(args[index] + " requires a value");
            }
            switch (args[index]) {
                case "--value-domain", "--value-domains" -> valueDomain = Path.of(args[index + 1]);
                case "--eligibility-result" -> eligibilityResult = Path.of(args[index + 1]);
                case "--maude" -> maude = args[index + 1];
                case "--http-probe-alias" -> httpProbeAlias = args[index + 1];
                case "--one-deviation" -> {
                    if (!"true".equals(args[index + 1]) && !"false".equals(args[index + 1])) {
                        throw new IllegalArgumentException("--one-deviation requires true or false");
                    }
                    oneDeviation = Boolean.parseBoolean(args[index + 1]);
                }
                case "--maude-timeout-seconds" -> {
                    try {
                        maudeTimeoutSeconds = Integer.parseInt(args[index + 1]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(
                                "--maude-timeout-seconds requires a positive integer", e);
                    }
                    if (maudeTimeoutSeconds <= 0) {
                        throw new IllegalArgumentException(
                                "--maude-timeout-seconds requires a positive integer");
                    }
                }
                case "--max-normal-steps-per-star" -> {
                    try {
                        maxNormalStepsPerStar = Integer.parseInt(args[index + 1]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(
                                "--max-normal-steps-per-star requires a nonnegative integer", e);
                    }
                    if (maxNormalStepsPerStar < 0) {
                        throw new IllegalArgumentException(
                                "--max-normal-steps-per-star requires a nonnegative integer");
                    }
                }
                case "--pattern-step-bound" -> {
                    String[] parts = args[index + 1].split("=", 2);
                    if (parts.length != 2 || !parts[0].matches("P[1-5](?:(?:@)(?:baseline|resume_v3|resume_v3_after_hrr|resume_v2|full_reconnect|renegotiate_v2))?")) {
                        throw new IllegalArgumentException(
                                "--pattern-step-bound requires P1=count or P1@lifecycle_mode=count");
                    }
                    int bound;
                    try {
                        bound = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException(
                                "--pattern-step-bound requires a positive integer", e);
                    }
                    if (bound <= 0 || patternStepBounds.putIfAbsent(parts[0], bound) != null) {
                        throw new IllegalArgumentException(
                                "--pattern-step-bound requires a positive, unique pattern bound");
                    }
                }
                case "--max-results" -> {
                    try {
                        maxResults = Integer.parseInt(args[index + 1]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("--max-results requires a positive integer", e);
                    }
                }
                default -> throw new IllegalArgumentException("Unknown --generate-batch option: " + args[index]);
            }
        }
        BatchScenarioGenerator.Result result = new BatchScenarioGenerator().generate(
                profile, deviation, scenario, valueDomain, output, maude, maxResults,
                eligibilityResult, oneDeviation, maudeTimeoutSeconds, maxNormalStepsPerStar,
                patternStepBounds, httpProbeAlias);
        System.out.println("Batch manifest: " + result.manifestPath());
        System.out.println("Bindings: " + result.bindingCount()
                + ", raw results: " + result.rawResultCount()
                + ", unique Scen within calls: " + result.uniqueScenCount()
                + ", unique Java tests: " + result.uniqueJavaTestCount());
        if (result.errorCount() != 0) {
            throw new IllegalStateException(result.errorCount() + " binding(s) failed; inspect batch manifest");
        }
    }

    private record GenerateUserOptions(Path outputDir, String maudePath, Path valueDomainPath,
                                       Integer maxResults) {
    }

    private static GenerateUserOptions parseGenerateUserOptions(String[] args) {
        Path outputDir = Path.of(DEFAULT_USER_OUTPUT_DIR);
        String maudePath = DEFAULT_MAUDE_EXECUTABLE;
        Path valueDomainPath = null;
        Integer maxResults = null;
        int positional = 0;
        int index = 4;
        while (index < args.length) {
            String argument = args[index];
            if ("--value-domain".equals(argument) || "--value-domains".equals(argument)) {
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException(argument + " requires a valuedomains.dsl path");
                }
                valueDomainPath = Path.of(args[index + 1]);
                index += 2;
                continue;
            }
            if ("--max-results".equals(argument)) {
                if (index + 1 >= args.length) {
                    throw new IllegalArgumentException("--max-results requires a positive integer");
                }
                try {
                    maxResults = Integer.parseInt(args[index + 1]);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("--max-results requires a positive integer", e);
                }
                if (maxResults <= 0) {
                    throw new IllegalArgumentException("--max-results requires a positive integer");
                }
                index += 2;
                continue;
            }
            if (argument.startsWith("--")) {
                throw new IllegalArgumentException("Unknown --generate-user option: " + argument);
            }
            if (positional == 0) {
                outputDir = Path.of(argument);
            } else if (positional == 1) {
                maudePath = argument;
            } else {
                throw new IllegalArgumentException("Unexpected --generate-user positional argument: "
                        + argument);
            }
            positional++;
            index++;
        }
        return new GenerateUserOptions(outputDir, maudePath, valueDomainPath, maxResults);
    }

    private static void runScenario(String[] args) {
        if (args.length < 10) {
            System.err.println("Usage: --run [scenario path] [mode] [ip] [port] [ca certificate path] [certificate path] [private key path] [tls-attacker configuration path] [output file path] [--profile tls profile path] [--byte-profile tlsprofile.dsl] [--byte-deviation deviation.dsl] [--byte-value-domain valuedomains.dsl] [--http-probe-alias connection-alias]");
            System.exit(1);
        }
        String scenarioPath = args[1];
        String testerMode = args[2];
        String testerIp = args[3];
        int testerPort = Integer.parseInt(args[4]);
        String caCertificatePath = args[5];
        String certificatePath = args[6];
        String privateKeyPath = args[7];
        String tlsAttackerConfigPath = args[8];
        String outputPath = args[9];
        RunOptions runOptions = parseRunOptions(args);
        Path targetProfilePath = runOptions.targetProfilePath();

        System.out.println("   Run formal mta.scenario");
        System.out.println("   Scenario path : " + scenarioPath);
        System.out.println("   Mode : " + testerMode);
        System.out.println("   IP : " + testerIp);
        System.out.println("   Port : " + testerPort);
        System.out.println("   CA certificate path : " + caCertificatePath);
        System.out.println("   Certificate path : " + certificatePath);
        System.out.println("   Private key path : " + privateKeyPath);
        System.out.println("   TLS attacker configuration path : " + tlsAttackerConfigPath);
        System.out.println("   Output path : " + outputPath);
        if (targetProfilePath != null) {
            System.out.println("   TLS profile path : " + targetProfilePath);
        }

        ScenarioRunner scenarioRunner = new ScenarioRunner(
                Path.of(scenarioPath),
                testerMode,
                testerIp,
                testerPort,
                caCertificatePath,
                certificatePath,
                privateKeyPath,
                Path.of(tlsAttackerConfigPath),
                Path.of(outputPath),
                targetProfilePath,
                runOptions.byteProfilePath() == null ? targetProfilePath : runOptions.byteProfilePath(),
                runOptions.byteDeviationPath(),
                runOptions.byteValueDomainPath());
        if (runOptions.httpProbeAlias() != null) {
            if (!"client".equalsIgnoreCase(testerMode)) {
                throw new IllegalArgumentException("HTTP probe currently requires a client tester");
            }
            scenarioRunner.withHttpProbe(runOptions.httpProbeAlias());
        }
        scenarioRunner.execute();
    }

    private record RunOptions(Path targetProfilePath, Path byteProfilePath, Path byteDeviationPath,
                              Path byteValueDomainPath, String httpProbeAlias) { }

    private static RunOptions parseRunOptions(String[] args) {
        Path profilePath = null;
        Path byteProfile = null;
        Path byteDeviation = null;
        Path byteValueDomain = null;
        String httpProbeAlias = null;
        int index = 10;
        while (index < args.length) {
            if (index + 1 >= args.length) {
                throw new IllegalArgumentException(args[index] + " requires a value");
            }
            String argument = args[index + 1];
            switch (args[index]) {
                case "--profile" -> profilePath = Path.of(argument);
                case "--byte-profile" -> byteProfile = Path.of(argument);
                case "--byte-deviation" -> byteDeviation = Path.of(argument);
                case "--byte-value-domain" -> byteValueDomain = Path.of(argument);
                case "--http-probe-alias" -> httpProbeAlias = argument;
                default -> throw new IllegalArgumentException("Unknown --run option: " + args[index]);
            }
            index += 2;
        }
        return new RunOptions(profilePath, byteProfile, byteDeviation, byteValueDomain,
                httpProbeAlias);
    }

    private static void runVisualizer(String[] args) {
        // --visual 127.0.0.1 19001 19002 /home/jaehun/visualizer/TLS_system/TLS/Result
        System.out.println("Usage: --visual [sendIp] [sendPort] [receivePort] [sharedFolderPath]");

        String targetIp = args[1];
        int targetPort = Integer.parseInt(args[2]);
        int receivePort = Integer.parseInt(args[3]);
        String sharedFolderPath = args[4];

        System.out.println("Send to " + targetIp + ":" + targetPort);
        System.out.println("Receive at port " + receivePort);
        System.out.println("Shared folder path " + sharedFolderPath);

        VisualizerConnector visualizerConnector = new VisualizerConnector(targetIp, targetPort, receivePort, sharedFolderPath);
        visualizerConnector.connect();

    }
}
