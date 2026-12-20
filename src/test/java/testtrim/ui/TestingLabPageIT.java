package testtrim.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.io.TempDir;
import testtrim.io.CsvLoader;
import testtrim.io.CsvWriter;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.TableModel;
import org.junit.jupiter.api.Test;
import testtrim.io.SampleDatasets;
import testtrim.lab.ExampleProject;
import testtrim.model.CoverageModel;

class TestingLabPageIT {

    private final AppState state = new AppState();
    private CoverageModel measured;
    @TempDir Path output;

    @Test
    void workflowFillsEveryViewFromRealRuns() throws Exception {
        TestingLabPage page = createPage();
        run(page, ExampleProject.CHECKOUT);
        TableModel outcomes = table(page, 0);
        TableModel reduction = table(page, 3);
        TableModel faults = table(page, 4);
        assertEquals(17, outcomes.getRowCount());
        assertEquals(3, reduction.getRowCount());
        assertEquals("Preserved", reduction.getValueAt(1, 7));
        assertEquals("Preserved", reduction.getValueAt(2, 7));
        assertEquals(3, faults.getRowCount());
        assertEquals("Detects", faults.getValueAt(0, 2));
        assertTrue(label(page, "Reduced suites pass"), "success banner");

        SwingUtilities.invokeAndWait(() -> find(page, "Open in Mathematics Lab").doClick());
        assertEquals(16, measured.testCount());

        SwingUtilities.invokeAndWait(() -> find(page, "Export matrix CSV").doClick());
        CoverageModel reloaded = CsvLoader.load(output.resolve("measured.csv"));
        assertEquals(measured.requirementIds(), reloaded.requirementIds());
        assertEquals(measured.testIds(), reloaded.testIds());
        assertEquals(measured.coverageRelation(), reloaded.coverageRelation());
    }

    @Test
    void failingSuiteShowsTheBlockedBanner() throws Exception {
        TestingLabPage page = createPage();
        run(page, ExampleProject.CHECKOUT_DEFECT);
        assertTrue(label(page, "Optimisation blocked"));
        assertEquals(0, table(page, 3).getRowCount());
        assertEquals(17, table(page, 0).getRowCount());
        assertTrue(!find(page, "Export matrix CSV").isEnabled());
    }

    private TestingLabPage createPage() throws Exception {
        state.load(SampleDatasets.load("greedy-counterexample.csv"), "test");
        TestingLabPage[] holder = new TestingLabPage[1];
        SwingUtilities.invokeAndWait(() -> holder[0] = new TestingLabPage(state, new Navigator() {
            @Override
            public void show(String navLabel) {
            }

            @Override
            public void openCsv() {
            }

            @Override
            public void loadSample(SampleDatasets.Sample sample) {
            }

            @Override
            public boolean confirmDiscard(String action) {
                return true;
            }

            @Override
            public void exportMeasured(CoverageModel model) {
                try {
                    CsvWriter.write(model, output.resolve("measured.csv"));
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }

            @Override
            public void loadMeasured(CoverageModel model, String source) {
                measured = model;
            }
        }));
        return holder[0];
    }

    private static void run(TestingLabPage page, ExampleProject example) throws Exception {
        @SuppressWarnings("unchecked")
        SwingWorker<Void, Runnable>[] worker = new SwingWorker[1];
        SwingUtilities.invokeAndWait(() -> worker[0] = page.start(example));
        worker[0].get(5, TimeUnit.MINUTES);
        Thread.sleep(300);
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static TableModel table(TestingLabPage page, int index) {
        return tables(page).get(index).getModel();
    }

    private static java.util.List<JTable> tables(java.awt.Container root) {
        java.util.List<JTable> found = new java.util.ArrayList<>();
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof JTable t) {
                found.add(t);
            } else if (c instanceof java.awt.Container child) {
                found.addAll(tables(child));
            }
        }
        return found;
    }

    private static boolean label(java.awt.Container root, String prefix) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof JLabel l && l.getText() != null && l.getText().startsWith(prefix)) {
                return true;
            }
            if (c instanceof java.awt.Container child && label(child, prefix)) {
                return true;
            }
        }
        return false;
    }

    private static FlatButton find(java.awt.Container root, String text) {
        for (java.awt.Component c : root.getComponents()) {
            if (c instanceof FlatButton b && text.equals(b.getText())) {
                return b;
            }
            if (c instanceof java.awt.Container child) {
                FlatButton b = find(child, text);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }
}
