package testtrim.lab;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Runs JUnit 5 tests of a {@link Workspace} in a fresh JVM through the JUnit console launcher,
 * optionally with the JaCoCo agent attached, and reads the outcomes from the XML report.
 */
public final class JUnitRunner {

    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(90);

    public record RunResult(List<TestOutcome> outcomes, long wallNanos, Path execFile, Path log) {

        public long count(TestOutcome.Status status) {
            return outcomes.stream().filter(o -> o.status() == status).count();
        }

        public boolean anyFailed() {
            return outcomes.stream().anyMatch(TestOutcome::failed);
        }
    }

    private final LabTools tools;
    private final Duration timeout;

    public JUnitRunner(LabTools tools, Duration timeout) {
        this.tools = tools;
        this.timeout = timeout;
    }

    /**
     * Runs {@code selection}, or every test in the test classes folder when it is null.
     * When {@code execFile} is not null, the JaCoCo agent writes line execution data there.
     */
    public RunResult run(Workspace workspace, List<TestCaseId> selection, Path execFile, Path runDir)
            throws LabException {
        checkCancelled();
        try {
            Path attempt = Files.createTempDirectory(Files.createDirectories(runDir.toAbsolutePath()), "attempt-");
            Path reports = attempt.resolve("reports");
            if (execFile != null) {
                execFile = attempt.resolve(execFile.getFileName());
            }
            List<String> command = new ArrayList<>();
            command.add(tools.java().toString());
            if (execFile != null) {
                command.add("-javaagent:" + tools.jacocoAgent() + "=destfile=" + execFile.getFileName()
                        + ",append=false,dumponexit=true,output=file,inclnolocationclasses=false");
            }
            command.add("-Djava.awt.headless=true");
            command.add("-jar");
            command.add(tools.junitConsole().toString());
            command.add("execute");
            command.add("--disable-banner");
            command.add("--disable-ansi-colors");
            command.add("--details=summary");
            command.add("--include-engine=junit-jupiter");
            command.add("--config=junit.jupiter.execution.parallel.enabled=false");
            command.add("--fail-if-no-tests");
            command.add("--class-path");
            command.add(workspace.classes() + File.pathSeparator + workspace.testClasses());
            if (selection == null) {
                command.add("--scan-class-path");
                command.add(workspace.testClasses().toString());
            } else {
                for (TestCaseId id : selection) {
                    command.add("--select-method");
                    command.add(id.selector());
                }
            }
            command.add("--reports-dir");
            command.add(reports.toString());

            Path log = attempt.resolve("console.log");
            ProcessBuilder builder = new ProcessBuilder(command)
                    .directory(attempt.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(log.toFile());
            long start = System.nanoTime();
            checkCancelled();
            Process process = builder.start();
            boolean finished;
            try {
                finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                stop(process);
                Thread.currentThread().interrupt();
                throw new LabException(LabException.Kind.CANCELLED, "Test run cancelled");
            }
            long wall = System.nanoTime() - start;
            if (!finished) {
                stop(process);
                throw new LabException(LabException.Kind.TIMEOUT,
                        "The test JVM did not finish within " + timeout.toSeconds() + " s. Log: " + log);
            }
            int exit = process.exitValue();
            Path xml = reports.resolve("TEST-junit-jupiter.xml");
            if (exit == 2 || !Files.isRegularFile(xml)) {
                throw new LabException(exit == 2 ? LabException.Kind.NO_TESTS_FOUND : LabException.Kind.PROCESS_ERROR,
                        (exit == 2 ? "JUnit found no tests to run." : "JUnit exited with code " + exit + " and wrote no report.")
                                + "\n" + tail(log));
            }
            List<TestOutcome> outcomes = parse(xml).stream().map(outcome ->
                    outcome.status() == TestOutcome.Status.SKIPPED
                            && workspace.project().isIntentionallyDisabled(outcome.id(), outcome.message())
                        ? new TestOutcome(outcome.id(), TestOutcome.Status.DISABLED, outcome.message(), outcome.seconds())
                        : outcome).toList();
            if (outcomes.isEmpty()) {
                throw new LabException(LabException.Kind.NO_TESTS_FOUND, "The JUnit report lists no tests.\n" + tail(log));
            }
            if (exit != 0 && outcomes.stream().noneMatch(TestOutcome::failed)) {
                throw new LabException(LabException.Kind.PROCESS_ERROR,
                        "JUnit exited with code " + exit + " but reported no failing test.\n" + tail(log));
            }
            validateIdentities(selection, outcomes);
            if (execFile != null && (!Files.isRegularFile(execFile) || Files.size(execFile) == 0)) {
                throw new LabException(LabException.Kind.MISSING_EXECUTION_DATA,
                        "The JaCoCo agent wrote no execution data to " + execFile + "\n" + tail(log));
            }
            return new RunResult(List.copyOf(outcomes), wall, execFile, log);
        } catch (IOException e) {
            throw new LabException(LabException.Kind.PROCESS_ERROR, "Cannot start the test JVM: " + e.getMessage(), e);
        }
    }

    static void validateIdentities(List<TestCaseId> selection, List<TestOutcome> outcomes) throws LabException {
        Set<TestCaseId> actual = new HashSet<>();
        for (TestOutcome outcome : outcomes) {
            if (!actual.add(outcome.id())) {
                throw new LabException(LabException.Kind.PROCESS_ERROR,
                        "Duplicate JUnit outcome: " + outcome.id().selector());
            }
        }
        if (selection != null && (selection.size() != actual.size() || !actual.containsAll(selection)
                || new HashSet<>(selection).size() != selection.size())) {
            throw new LabException(LabException.Kind.PROCESS_ERROR,
                    "JUnit test identities differ. Expected " + selection + "; reported "
                            + outcomes.stream().map(TestOutcome::id).toList());
        }
    }

    static void checkCancelled() throws LabException {
        if (Thread.currentThread().isInterrupted()) {
            throw new LabException(LabException.Kind.CANCELLED, "Test run cancelled");
        }
    }

    private static void stop(Process process) {
        List<ProcessHandle> children = process.descendants().toList();
        children.forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        boolean interrupted = false;
        try {
            for (ProcessHandle handle : java.util.stream.Stream.concat(children.stream(), java.util.stream.Stream.of(process.toHandle())).toList()) {
                while (handle.isAlive() && System.nanoTime() < deadline) {
                    try {
                        handle.onExit().get(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
                    } catch (InterruptedException e) {
                        interrupted = true;
                    } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
                        break;
                    }
                }
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    static List<TestOutcome> parse(Path xml) throws LabException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document document = builder.parse(xml.toFile());
            NodeList cases = document.getElementsByTagName("testcase");
            List<TestOutcome> outcomes = new ArrayList<>();
            for (int i = 0; i < cases.getLength(); i++) {
                Element testcase = (Element) cases.item(i);
                String name = testcase.getAttribute("name");
                String method = name.endsWith("()") ? name.substring(0, name.length() - 2) : name;
                TestCaseId id = new TestCaseId(testcase.getAttribute("classname"), method);
                double seconds = parseSeconds(testcase.getAttribute("time"));
                TestOutcome.Status status = TestOutcome.Status.PASSED;
                String message = "";
                for (Node child = testcase.getFirstChild(); child != null; child = child.getNextSibling()) {
                    if (child instanceof Element element) {
                        switch (element.getTagName()) {
                            case "failure" -> {
                                status = TestOutcome.Status.FAILED;
                                message = firstLine(element);
                            }
                            case "error" -> {
                                status = TestOutcome.Status.ERROR;
                                message = firstLine(element);
                            }
                            case "skipped" -> {
                                status = TestOutcome.Status.SKIPPED;
                                message = element.getAttribute("message");
                                if (message.isBlank()) {
                                    message = element.getTextContent().strip();
                                }
                            }
                            default -> {
                            }
                        }
                    }
                }
                outcomes.add(new TestOutcome(id, status, message, seconds));
            }
            outcomes.sort((a, b) -> a.id().compareTo(b.id()));
            return outcomes;
        } catch (Exception e) {
            throw new LabException(LabException.Kind.PROCESS_ERROR, "Cannot read JUnit report " + xml + ": " + e.getMessage(), e);
        }
    }

    private static String firstLine(Element element) {
        String message = element.getAttribute("message");
        if (message.isBlank()) {
            message = element.getTextContent().strip();
        }
        int newline = message.indexOf('\n');
        return newline < 0 ? message : message.substring(0, newline);
    }

    private static double parseSeconds(String text) {
        try {
            return Double.parseDouble(text.replace(",", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String tail(Path log) {
        try {
            List<String> lines = Files.readAllLines(log, StandardCharsets.UTF_8);
            return String.join("\n", lines.subList(Math.max(0, lines.size() - 15), lines.size()));
        } catch (IOException e) {
            return "(no log)";
        }
    }
}
