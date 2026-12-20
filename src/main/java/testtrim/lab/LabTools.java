package testtrim.lab;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Locates the JaCoCo agent and the JUnit console launcher that the build copies to {@code target/lib/tools}. */
public record LabTools(Path jacocoAgent, Path junitConsole, Path java) {

    public static final String PROPERTY = "testtrim.tools";

    public static LabTools locate() throws LabException {
        List<Path> candidates = new ArrayList<>();
        String configured = System.getProperty(PROPERTY);
        if (configured != null && !configured.isBlank()) {
            candidates.add(Path.of(configured));
        }
        try {
            Path code = Path.of(LabTools.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            candidates.add(code.getParent().resolve("lib").resolve("tools"));
        } catch (URISyntaxException | SecurityException ignored) {
        }
        candidates.add(Path.of("target", "lib", "tools"));
        for (Path dir : candidates) {
            Path agent = dir.resolve("jacocoagent.jar");
            Path console = dir.resolve("junit-console.jar");
            if (Files.isRegularFile(agent) && Files.isRegularFile(console)) {
                return new LabTools(agent.toAbsolutePath(), console.toAbsolutePath(), javaExecutable());
            }
        }
        throw new LabException(LabException.Kind.TOOLS_MISSING,
                "jacocoagent.jar and junit-console.jar were not found. Build with ./mvnw package, "
                        + "or set -D" + PROPERTY + "=<folder>. Looked in: " + candidates);
    }

    static Path javaExecutable() {
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        return Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java");
    }
}
