package testtrim.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;
import org.jacoco.core.analysis.Analyzer;
import org.jacoco.core.analysis.CoverageBuilder;
import org.jacoco.core.analysis.IClassCoverage;
import org.jacoco.core.analysis.ICounter;
import org.jacoco.core.analysis.ISourceNode;
import org.jacoco.core.data.ExecutionDataStore;
import org.jacoco.core.tools.ExecFileLoader;

/** Reads a JaCoCo execution data file and maps it to source lines of the compiled application classes. */
public final class LineCoverage {

    /** Lines with at least one instruction executed, and all lines that contain instructions. */
    public record Snapshot(SortedSet<SourceLine> covered, SortedSet<SourceLine> executable) {

        public SortedSet<SourceLine> uncovered() {
            SortedSet<SourceLine> rest = new TreeSet<>(executable);
            rest.removeAll(covered);
            return Collections.unmodifiableSortedSet(rest);
        }
    }

    private LineCoverage() {
    }

    public static Snapshot analyze(Path classes, Path execFile) throws LabException {
        if (execFile == null || !Files.isRegularFile(execFile)) {
            throw new LabException(LabException.Kind.MISSING_EXECUTION_DATA, "Execution data file not found: " + execFile);
        }
        ExecFileLoader loader = new ExecFileLoader();
        try {
            loader.load(execFile.toFile());
        } catch (IOException e) {
            throw new LabException(LabException.Kind.INCONSISTENT_COVERAGE,
                    "Execution data file " + execFile + " is unreadable: " + e.getMessage(), e);
        }
        ExecutionDataStore store = loader.getExecutionDataStore();
        if (store.getContents().isEmpty()) {
            throw new LabException(LabException.Kind.MISSING_EXECUTION_DATA,
                    "Execution data file " + execFile + " contains no class data.");
        }
        CoverageBuilder builder = new CoverageBuilder();
        try {
            new Analyzer(store, builder).analyzeAll(classes.toFile());
        } catch (IOException e) {
            throw new LabException(LabException.Kind.CLASS_MISMATCH, "Cannot analyse classes in " + classes + ": " + e.getMessage(), e);
        }
        if (!builder.getNoMatchClasses().isEmpty()) {
            List<String> names = new ArrayList<>();
            builder.getNoMatchClasses().forEach(c -> names.add(c.getName()));
            throw new LabException(LabException.Kind.CLASS_MISMATCH,
                    "Execution data was recorded for different class files: " + names);
        }
        SortedSet<SourceLine> covered = new TreeSet<>();
        SortedSet<SourceLine> executable = new TreeSet<>();
        for (IClassCoverage cls : builder.getClasses()) {
            if (cls.getFirstLine() == ISourceNode.UNKNOWN_LINE) {
                if (cls.getInstructionCounter().getTotalCount() > 0) {
                    throw new LabException(LabException.Kind.INCONSISTENT_COVERAGE,
                            cls.getName() + " has no line numbers. Compile with -g.");
                }
                continue;
            }
            String file = (cls.getPackageName().isEmpty() ? "" : cls.getPackageName() + "/") + cls.getSourceFileName();
            for (int line = cls.getFirstLine(); line <= cls.getLastLine(); line++) {
                int status = cls.getLine(line).getStatus();
                if (status == ICounter.EMPTY) {
                    continue;
                }
                SourceLine id = new SourceLine(file, line);
                executable.add(id);
                if (status == ICounter.PARTLY_COVERED || status == ICounter.FULLY_COVERED) {
                    covered.add(id);
                }
            }
        }
        return new Snapshot(Collections.unmodifiableSortedSet(covered), Collections.unmodifiableSortedSet(executable));
    }
}
