package mta.scenario;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import mta.user.common.ByteReferenceRegistry;
import de.rub.nds.tlsattacker.core.workflow.observation.ExecutionEventEmitter;

import javax.tools.*;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

public class ScenarioExecutor {

    private static final Logger LOGGER = LogManager.getLogger(ScenarioExecutor.class);

    private final String scenario;
    private final String tlsAttackerConfigPath;
    private final TargetExecutionMetadata targetExecutionMetadata;
    private final MitmRuntimeConfig mitmRuntimeConfig;
    private final ByteReferenceRegistry byteReferences;
    private final String httpProbeAlias;

    public ScenarioExecutor(String scenario, String tlsAttackerConfigPath) {
        this(scenario, tlsAttackerConfigPath, TargetExecutionMetadata.empty());
    }

    public ScenarioExecutor(String scenario,
                            String tlsAttackerConfigPath,
                            TargetExecutionMetadata targetExecutionMetadata) {
        this(scenario, tlsAttackerConfigPath, targetExecutionMetadata, null);
    }

    public ScenarioExecutor(String scenario,
                            String tlsAttackerConfigPath,
                            TargetExecutionMetadata targetExecutionMetadata,
                            MitmRuntimeConfig mitmRuntimeConfig) {
        this(scenario, tlsAttackerConfigPath, targetExecutionMetadata, mitmRuntimeConfig, null);
    }

    public ScenarioExecutor(String scenario,
                            String tlsAttackerConfigPath,
                            TargetExecutionMetadata targetExecutionMetadata,
                            MitmRuntimeConfig mitmRuntimeConfig,
                            ByteReferenceRegistry byteReferences) {
        this(scenario, tlsAttackerConfigPath, targetExecutionMetadata,
                mitmRuntimeConfig, byteReferences, null);
    }

    public ScenarioExecutor(String scenario,
                            String tlsAttackerConfigPath,
                            TargetExecutionMetadata targetExecutionMetadata,
                            MitmRuntimeConfig mitmRuntimeConfig,
                            ByteReferenceRegistry byteReferences,
                            String httpProbeAlias) {
        this.scenario = scenario;
        this.tlsAttackerConfigPath = tlsAttackerConfigPath;
        this.targetExecutionMetadata = targetExecutionMetadata == null
                ? TargetExecutionMetadata.empty()
                : targetExecutionMetadata;
        this.mitmRuntimeConfig = mitmRuntimeConfig;
        this.byteReferences = byteReferences;
        this.httpProbeAlias = httpProbeAlias;
    }

    /** Build the exact Java source used by execute(), without starting a TLS session. */
    public String javaSource() {
        return "import mta.maude.constant.*;\n" +
                               "import mta.protocol.*;\n" +
                               "import mta.scenario.ScenarioExecutionContextHolder;\n" +
                               "import mta.scenario.session.TLSSession;\n"+
                               "import java.io.File;\n"+
                               "import java.io.PrintStream;\n"+
                               "import java.io.FileNotFoundException;\n"+
                               "public class ScenarioTest {\n" +
                               "  public static void main(String[] args) {\n" +
                               "    TLSSession session = null;\n" +
                               "    try {\n" +
                               "      session = new TLSSession(\"" + javaString(this.tlsAttackerConfigPath) + "\", ScenarioExecutionContextHolder.currentOrEmpty(), ScenarioExecutionContextHolder.currentMitmConfig());\n" +
                               this.scenario + "\n" +
                               (httpProbeAlias == null ? "" :
                                       "      session.appendHttpProbe(\"" + javaString(httpProbeAlias) + "\");\n") +
                               "      session.execute();\n" +
                               "    } finally {\n" +
                               "      if (session != null) {\n" +
                               "        session.exit();\n" +
                               "      }\n" +
                               "    }\n" +
                               "  }\n" +
                               "}\n";
    }

    /** Validate generated Java independently of any target TLS process or network connection. */
    public void compileOnly() {
        compile(javaSource());
    }

    public void execute(){
        String source = javaSource();
        Class<?> compiledClass = compile(source);
        if (ExecutionEventEmitter.structuredOutputEnabled()) {
            ExecutionEventEmitter.emit("TESTER", "TEST_CASE_PREPARED",
                    "java_source_sha256", sha256(source),
                    "java_source_bytes", source.getBytes(StandardCharsets.UTF_8).length);
        }

        Method mainMethod = null;
        try {
            mainMethod = compiledClass.getMethod("main", String[].class);
            ScenarioExecutionContextHolder.set(targetExecutionMetadata);
            ScenarioExecutionContextHolder.setMitmConfig(mitmRuntimeConfig);
            ScenarioExecutionContextHolder.setByteReferences(byteReferences);
            mainMethod.invoke(null, (Object) new String[]{});
        } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
            throw new RuntimeException(e);
        } finally {
            ScenarioExecutionContextHolder.clear();
        }
    }

    private static String sha256(String source) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(source.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private Class<?> compile(String classTemplate) {

        LOGGER.debug("classTemplate = {}", classTemplate);

        // JavaCompiler
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("Java Compiler is not available. Use a JDK instead of a JRE.");
        }
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        JavaFileObject javaFile = new InMemoryJavaFileObject("ScenarioTest", classTemplate);
        StandardJavaFileManager standardFileManager = compiler.getStandardFileManager(diagnostics, null, null);
        InMemoryClassFileManager fileManager = new InMemoryClassFileManager(standardFileManager);

        Iterable<String> options = Arrays.asList(
                "-proc:none",
                "-classpath", System.getProperty("java.class.path")
        );

        Iterable<? extends JavaFileObject> compilationUnits = Arrays.asList(javaFile);
        JavaCompiler.CompilationTask task = compiler.getTask(null, fileManager, diagnostics, options, null, compilationUnits);

        boolean success = false;
        success = task.call();

        for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
            System.err.println(diagnostic.getMessage(null));
        }

        if (!success) {
            throw new RuntimeException("ScenarioTest compilation failed");
        }

        ClassLoader classLoader = fileManager.getClassLoader(null);
        try {
            return classLoader.loadClass("ScenarioTest");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    private static String javaString(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    static class InMemoryClassFileManager extends ForwardingJavaFileManager<StandardJavaFileManager> {
        private final Map<String, ByteArrayJavaFileObject> classFileObjects = new HashMap<>();

        protected InMemoryClassFileManager(StandardJavaFileManager fileManager) {
            super(fileManager);
        }

        @Override
        public JavaFileObject getJavaFileForOutput(Location location, String className, JavaFileObject.Kind kind, FileObject sibling) {
            ByteArrayJavaFileObject fileObject = new ByteArrayJavaFileObject(className, kind);
            classFileObjects.put(className, fileObject);
            return fileObject;
        }

        @Override
        public ClassLoader getClassLoader(Location location) {
            return new InMemoryClassLoader(classFileObjects);
        }
    }

    static class InMemoryJavaFileObject extends SimpleJavaFileObject {
        private final String sourceCode;

        public InMemoryJavaFileObject(String className, String sourceCode) {
            super(URI.create("string:///" + className + Kind.SOURCE.extension), Kind.SOURCE);
            this.sourceCode = sourceCode;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return sourceCode;
        }
    }


    static class ByteArrayJavaFileObject extends SimpleJavaFileObject {
        private final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        protected ByteArrayJavaFileObject(String className, Kind kind) {
            super(java.net.URI.create("bytes:///" + className.replace('.', '/') + kind.extension), kind);
        }

        @Override
        public OutputStream openOutputStream() {
            return outputStream;
        }

        public byte[] getBytes() {
            return outputStream.toByteArray();
        }
    }

    static class InMemoryClassLoader extends ClassLoader {
        private final Map<String, ByteArrayJavaFileObject> classFileObjects;

        public InMemoryClassLoader(Map<String, ByteArrayJavaFileObject> classFileObjects) {
            this.classFileObjects = classFileObjects;
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            ByteArrayJavaFileObject fileObject = classFileObjects.get(name);
            if (fileObject == null) {
                return super.findClass(name);
            }
            byte[] bytes = fileObject.getBytes();
            return defineClass(name, bytes, 0, bytes.length);
        }
    }
}
