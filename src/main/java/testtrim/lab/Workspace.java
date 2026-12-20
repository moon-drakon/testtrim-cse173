package testtrim.lab;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

/**
 * An extracted and compiled example project. The application classes are compiled once and
 * fingerprinted with SHA-256, so every later run can prove it used the same class files.
 */
public final class Workspace {

    private final ExampleProject project;
    private final Path root;
    private final Path classes;
    private final Path testClasses;
    private final List<String> sources;
    private Map<String, String> fingerprint = Map.of();

    private Workspace(ExampleProject project, Path root, List<String> sources) {
        this.project = project;
        this.root = root;
        this.classes = root.resolve("build").resolve("classes");
        this.testClasses = root.resolve("build").resolve("test-classes");
        this.sources = sources;
    }

    public static Workspace create(ExampleProject project, Path root, LabTools tools) throws LabException {
        try {
            Path parent = Files.createDirectories(root.toAbsolutePath().normalize());
            Path build = Files.createTempDirectory(parent, "workspace-");
            Workspace workspace = new Workspace(project, build, project.extractTo(build));
            workspace.compile(tools);
            workspace.fingerprint = workspace.hashClasses();
            return workspace;
        } catch (IOException e) {
            throw new LabException(LabException.Kind.COMPILE_ERROR, "Cannot prepare " + root + ": " + e.getMessage(), e);
        }
    }

    private void compile(LabTools tools) throws LabException, IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new LabException(LabException.Kind.COMPILE_ERROR,
                    "No Java compiler available. Run TestTrim on a JDK, not a JRE.");
        }
        compileSet(compiler, "src/main/java", classes, null);
        compileSet(compiler, "src/test/java", testClasses,
                classes + java.io.File.pathSeparator + tools.junitConsole());
    }

    private void compileSet(JavaCompiler compiler, String folder, Path output, String classpath)
            throws LabException, IOException {
        Files.createDirectories(output);
        List<String> args = new ArrayList<>(List.of("--release", "21", "-g", "-encoding", "UTF-8",
                "-proc:none", "-nowarn", "-d", output.toString()));
        if (classpath != null) {
            args.add("-cp");
            args.add(classpath);
        }
        for (String source : sources) {
            if (source.startsWith(folder + "/")) {
                args.add(root.resolve(source).toString());
            }
        }
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int status = compiler.run(null, errors, errors, args.toArray(String[]::new));
        if (status != 0) {
            throw new LabException(LabException.Kind.COMPILE_ERROR, folder + " did not compile:\n" + errors.toString(StandardCharsets.UTF_8));
        }
    }

    private Map<String, String> hashClasses() throws IOException {
        Map<String, String> hashes = new TreeMap<>();
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
                hashes.put(classes.relativize(file).toString().replace('\\', '/'),
                        HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file))));
            }
        }
        return hashes;
    }

    /** Throws if any application class file was added, removed or changed since compilation. */
    public void checkFingerprint() throws LabException {
        Map<String, String> now;
        try {
            now = hashClasses();
        } catch (IOException e) {
            throw new LabException(LabException.Kind.CLASS_MISMATCH, "Cannot read class files: " + e.getMessage(), e);
        }
        if (!now.equals(fingerprint)) {
            List<String> changed = new ArrayList<>();
            for (String name : new java.util.TreeSet<>(fingerprint.keySet())) {
                if (!fingerprint.get(name).equals(now.get(name))) {
                    changed.add(name);
                }
            }
            now.keySet().stream().filter(n -> !fingerprint.containsKey(n)).forEach(changed::add);
            throw new LabException(LabException.Kind.CLASS_MISMATCH,
                    "Application class files changed after compilation: " + changed);
        }
    }

    public ExampleProject project() {
        return project;
    }

    public Path root() {
        return root;
    }

    public Path classes() {
        return classes;
    }

    public Path testClasses() {
        return testClasses;
    }

    public Map<String, String> fingerprint() {
        return fingerprint;
    }

    public String fingerprintSummary() {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        fingerprint.forEach((name, hash) -> digest.update((name + "=" + hash + "\n").getBytes(StandardCharsets.UTF_8)));
        return HexFormat.of().formatHex(digest.digest()).substring(0, 16);
    }
}
