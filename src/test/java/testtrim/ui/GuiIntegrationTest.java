package testtrim.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

/**
 * Drives the pages through {@link AppState} without opening a window, so it runs headless in CI.
 */
class GuiIntegrationTest {

    private AppState state;
    private int refreshes;

    @BeforeEach
    void setUp() throws Exception {
        state = new AppState();
        new DashboardPage(state, new NoNavigation());
        new MatrixPage(state);
        new ComparisonPage(state);
        new AnalysisPage(state);
        new VerificationPage(state);
        state.onChange(() -> refreshes++);
        state.load(SampleDatasets.load("greedy-counterexample.csv"), "test");
    }

    @Test
    void loadingADatasetRefreshesEveryPage() {
        assertEquals(1, refreshes);
        assertEquals(List.of("T3", "T4"), state.analysis().exact().selectedIds());
        assertTrue(state.analysis().greedyInclusionMinimal());
    }

    @Test
    void togglingAMatrixCellRerunsBothAlgorithms() throws DatasetException {
        state.edit(d -> d.toggle("T3", "R10"));
        assertEquals(2, refreshes);
        assertTrue(state.model().coverageOf(2).contains("R10"));
        assertEquals(2, state.analysis().exact().size());

        state.edit(d -> {
            d.toggle("T3", "R6");
            d.toggle("T3", "R7");
            d.toggle("T3", "R8");
            d.toggle("T3", "R9");
        });
        assertEquals(List.of("T3"), state.analysis().exact().selectedIds(), "T3 now covers all of U");
    }

    @Test
    void removingTheOnlyCovererMakesTheDatasetInfeasible() throws DatasetException {
        state.edit(d -> d.toggle("T4", "R10"));
        assertFalse(state.analysis().feasible());
        assertEquals(List.of("R10"), state.analysis().exact().uncoverable());
    }

    @Test
    void invalidEditsAreRejectedAndLeaveTheDatasetUnchanged() {
        assertThrows(DatasetException.class, () -> state.edit(d -> d.addTest("T1")));
        assertThrows(DatasetException.class, () -> state.edit(d -> d.addRequirement("bad id")));
        assertThrows(DatasetException.class, () -> state.edit(d -> d.renameTest("T1", "T2")));
        assertEquals(4, state.model().testCount());
        assertEquals(1, refreshes);
    }

    @Test
    void reservedTestIdCannotBeAddedOrRenamed() throws Exception {
        for (String id : List.of("requirements", "Requirements", "REQUIREMENTS")) {
            assertThrows(DatasetException.class, () -> state.edit(d -> d.addTest(id)));
            assertThrows(DatasetException.class, () -> state.edit(d -> d.renameTest("T1", id)));
        }
        assertEquals(4, state.model().testCount());
        assertEquals(1, refreshes);
        state.edit(d -> d.renameTest("T1", "Requirements-1"));
        state.edit(d -> d.addRequirement("Requirements"));
        assertEquals(state.model().coverageRelation(), testtrim.io.CsvLoader.parse("reload",
                testtrim.io.CsvWriter.format(state.model())).coverageRelation());
    }

    @Test
    void analysisScopesAnyInfeasibleOptimumToTheCoverableSubset() throws Exception {
        state.edit(d -> d.addRequirement("Missing"));
        String html = AnalysisPage.html(state.analysis());
        assertTrue(html.contains("the minimum for W"));
        assertFalse(html.contains("The greedy suite is inclusion-minimal."));
        assertFalse(state.analysis().greedyInclusionMinimal());
    }

    @Test
    void renamingARequirementKeepsItsCoverage() throws DatasetException {
        state.edit(d -> d.renameRequirement("R10", "R-checkout"));
        CoverageModel model = state.model();
        assertTrue(model.coverageOf(model.indexOfTest("T4")).contains("R-checkout"));
        assertEquals(List.of("T3", "T4"), state.analysis().exact().selectedIds());
    }

    @Test
    void editorRespectsTheTestLimit() throws DatasetException {
        for (int i = 5; i <= CoverageModel.MAX_TESTS; i++) {
            int id = i;
            state.edit(d -> d.addTest("T" + id));
        }
        assertEquals(CoverageModel.MAX_TESTS, state.model().testCount());
        assertThrows(DatasetException.class, () -> state.edit(d -> d.addTest("T99")));
    }

    @Test
    void analysisTextReflectsTheActualResult() {
        String html = AnalysisPage.html(state.analysis());
        assertTrue(html.contains("{T3, T4}"));
        assertTrue(html.contains("The greedy suite is inclusion-minimal."));
        assertTrue(html.contains("|P(T)| = 2<sup>4</sup> = 16"));
    }

    @Test
    void clickingAMatrixCellTogglesTheRelation() {
        MatrixPage page = new MatrixPage(state);
        state.load(state.model(), "test");
        javax.swing.JTable table = find(page, javax.swing.JTable.class, t -> t.getColumnCount() == 10);
        table.setSize(table.getPreferredSize());
        java.awt.Rectangle cell = table.getCellRect(2, 9, true);
        table.dispatchEvent(new java.awt.event.MouseEvent(table, java.awt.event.MouseEvent.MOUSE_CLICKED,
                System.currentTimeMillis(), 0, cell.x + cell.width / 2, cell.y + cell.height / 2, 1, false));
        assertTrue(state.model().covers(2, 9), "T3 now covers R10");
    }

    @Test
    void verificationChipsAndFieldStayInSync() {
        VerificationPage page = new VerificationPage(state);
        state.load(state.model(), "test");
        page.verifyCustom("T3, T4");
        Chip t3 = find(page, Chip.class, c -> c.text().equals("T3"));
        Chip t1 = find(page, Chip.class, c -> c.text().equals("T1"));
        assertTrue(t3.isSelected());
        assertFalse(t1.isSelected());
        t1.dispatchEvent(new java.awt.event.MouseEvent(t1, java.awt.event.MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 2, 2, 1, false));
        javax.swing.JTextField field = find(page, javax.swing.JTextField.class, f -> true);
        assertEquals("T1, T3, T4", field.getText());
    }

    private static <T extends java.awt.Component> T find(java.awt.Container root, Class<T> type,
                                                         java.util.function.Predicate<T> test) {
        for (java.awt.Component child : root.getComponents()) {
            if (type.isInstance(child) && test.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof java.awt.Container container) {
                T found = findOrNull(container, type, test);
                if (found != null) {
                    return found;
                }
            }
        }
        throw new AssertionError("no " + type.getSimpleName() + " found");
    }

    private static <T extends java.awt.Component> T findOrNull(java.awt.Container root, Class<T> type,
                                                               java.util.function.Predicate<T> test) {
        try {
            return find(root, type, test);
        } catch (AssertionError e) {
            return null;
        }
    }

    @Test
    void editsMarkTheDatasetUnsavedUntilSaved() throws DatasetException {
        assertFalse(state.dirty());
        assertEquals(AppState.Mode.DECLARED, state.mode());
        state.edit(d -> d.toggle("T3", "R10"));
        assertTrue(state.dirty());
        state.markSaved("file: x.csv");
        assertFalse(state.dirty());
        assertEquals("file: x.csv", state.source());
    }

    @Test
    void editingAMeasuredMatrixMakesItDeclared() throws Exception {
        state.load(SampleDatasets.load("greedy-counterexample.csv"), "measured: checkout", AppState.Mode.MEASURED);
        assertEquals(AppState.Mode.MEASURED, state.mode());
        assertFalse(state.dirty());
        state.edit(d -> d.toggle("T3", "R10"));
        assertEquals(AppState.Mode.DECLARED, state.mode());
        assertTrue(state.source().startsWith("edited from measured"));
    }

    @Test
    void labPagesBuildWithoutAWindow() {
        new TestingLabPage(state, new NoNavigation());
        new ResearchLabPage(state);
    }

    @Test
    void keyboardControlsMoveSegmentsToggleChipsAndEditTheMatrix() {
        Segmented options = new Segmented("First", "Second");
        assertTrue(options.isFocusable());
        press(options, java.awt.event.KeyEvent.VK_RIGHT);
        assertEquals(1, options.selected());
        options.setEnabled(false);
        press(options, java.awt.event.KeyEvent.VK_LEFT);
        assertEquals(1, options.selected());

        Chip chip = Chip.toggle("T1", false, () -> { });
        assertTrue(chip.isFocusable());
        press(chip, java.awt.event.KeyEvent.VK_SPACE);
        assertTrue(chip.isSelected());

        MatrixPage page = new MatrixPage(state);
        state.load(state.model(), "keyboard");
        var table = find(page, javax.swing.JTable.class, component -> component.getColumnCount() > 2);
        assertTrue(table.isFocusable());
        table.changeSelection(0, 0, false, false);
        boolean originallyCovered = state.model().covers(0, 0);
        press(table, java.awt.event.KeyEvent.VK_SPACE);
        assertEquals(!originallyCovered, state.model().covers(0, 0));
        assertEquals(0, table.getSelectedRow());
        assertEquals(0, table.getSelectedColumn());
    }

    private static void press(javax.swing.JComponent component, int key) {
        var binding = component.getInputMap().get(javax.swing.KeyStroke.getKeyStroke(key, 0));
        component.getActionMap().get(binding).actionPerformed(
                new java.awt.event.ActionEvent(component, java.awt.event.ActionEvent.ACTION_PERFORMED, "test"));
    }

    private static final class NoNavigation implements Navigator {
        @Override
        public void exportMeasured(CoverageModel model) {
        }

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
        public void loadMeasured(CoverageModel model, String source) {
        }
    }
}
