package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import testtrim.Format;
import testtrim.verification.CoverageVerifier;

final class VerificationPage extends Page {

    static final String NAV = "Verification";

    private final Segmented source = new Segmented("Greedy suite", "Exact suite", "Custom suite");
    private final JPanel chipRow = Ui.wrap(6, 6);
    private final JTextField suiteField = new JTextField();
    private final Card banner = new Card(new BorderLayout(0, 4));
    private final JLabel bannerTitle = Ui.label(" ", Theme.HEADING, Theme.TEXT);
    private final JLabel bannerDetail = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final StatTile coverage = new StatTile("Covered");
    private final StatTile percent = new StatTile("Coverage");
    private final StatTile size = new StatTile("Suite size");
    private final StatTile missing = new StatTile("Missing");
    private final DefaultTableModel witnessModel = new DefaultTableModel(new String[] {"Requirement", "Witnesses in suite", "Status"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable witnessTable = new JTable(witnessModel);
    private final List<Chip> chips = new ArrayList<>();
    private boolean syncing;

    VerificationPage(AppState state) {
        super(state, NAV, "Independent check: ∀r ∈ U ∃t ∈ S such that r ∈ C(t)");
        addAction(source);
        source.onChange(index -> verifyCurrent());

        suiteField.setFont(Theme.MONO);
        suiteField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER_STRONG), BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        suiteField.addActionListener(e -> {
            source.setSelected(2);
            syncChipsFromField();
            verifyCurrent();
        });
        FlatButton verify = FlatButton.primary("Verify");
        verify.addActionListener(e -> {
            source.setSelected(2);
            syncChipsFromField();
            verifyCurrent();
        });
        JPanel fieldRow = Ui.row(10);
        fieldRow.add(Ui.label("Suite", Theme.SMALL, Theme.TEXT_MUTED), BorderLayout.WEST);
        fieldRow.add(suiteField, BorderLayout.CENTER);
        fieldRow.add(verify, BorderLayout.EAST);

        Card picker = Card.titled("Suite under test", Ui.stack(12, chipRow, fieldRow,
                Ui.label("Toggle test chips with Space or click, or type IDs separated by commas (unknown IDs are reported).",
                        Theme.SMALL, Theme.TEXT_FAINT)));

        banner.add(bannerTitle, BorderLayout.NORTH);
        banner.add(bannerDetail, BorderLayout.CENTER);

        JPanel tiles = new JPanel(new GridLayout(1, 4, 12, 0));
        tiles.setOpaque(false);
        tiles.add(coverage);
        tiles.add(percent);
        tiles.add(size);
        tiles.add(missing);

        Ui.styleTable(witnessTable);
        witnessTable.setRowSelectionAllowed(false);
        witnessTable.getColumnModel().getColumn(0).setPreferredWidth(120);
        witnessTable.getColumnModel().getColumn(1).setPreferredWidth(360);
        witnessTable.getColumnModel().getColumn(2).setPreferredWidth(120);
        witnessTable.getColumnModel().getColumn(2).setCellRenderer(new StatusRenderer());
        witnessTable.getColumnModel().getColumn(0).setCellRenderer(new MonoRenderer());
        witnessTable.getColumnModel().getColumn(1).setCellRenderer(new MonoRenderer());
        Card witnesses = Card.titled("Requirement-level witnesses", Ui.scroll(witnessTable));

        JPanel top = Ui.stack(14, picker, banner, tiles);
        JPanel body = new JPanel(new BorderLayout(0, 14));
        body.setOpaque(false);
        body.add(top, BorderLayout.NORTH);
        body.add(witnesses, BorderLayout.CENTER);
        JLabel note = Ui.label("The verifier uses java.util.Set operations only, never the solvers' bit masks. "
                + "It proves coverage, not optimality.", Theme.SMALL, Theme.TEXT_FAINT);
        body.add(note, BorderLayout.SOUTH);
        setBody(body);
        witnesses.setPreferredSize(new Dimension(10, 220));
    }

    @Override
    String navLabel() {
        return NAV;
    }

    /** Used by the screenshot tool to show the tampered-suite example. */
    void verifyCustom(String suite) {
        suiteField.setText(suite);
        source.setSelected(2);
        syncChipsFromField();
        verifyCurrent();
    }

    @Override
    void refresh(Analysis a) {
        chipRow.removeAll();
        chips.clear();
        for (String id : a.model().testIds()) {
            Chip chip = Chip.toggle(id, false, this::syncFieldFromChips);
            chips.add(chip);
            chipRow.add(chip);
        }
        chipRow.revalidate();
        chipRow.repaint();
        verifyCurrent();
    }

    private void syncFieldFromChips() {
        if (syncing) {
            return;
        }
        List<String> ids = new ArrayList<>();
        for (Chip chip : chips) {
            if (chip.isSelected()) {
                ids.add(chip.text());
            }
        }
        suiteField.setText(String.join(", ", ids));
        source.setSelected(2);
        verifyCurrent();
    }

    private void syncChipsFromField() {
        syncing = true;
        List<String> ids = parseField();
        for (Chip chip : chips) {
            chip.setSelected(ids.contains(chip.text()));
        }
        syncing = false;
    }

    private List<String> parseField() {
        List<String> ids = new ArrayList<>();
        for (String part : suiteField.getText().split(",")) {
            if (!part.isBlank()) {
                ids.add(part.trim());
            }
        }
        return ids;
    }

    private void verifyCurrent() {
        Analysis a = state.analysis();
        if (a == null) {
            return;
        }
        List<String> suite = switch (source.selected()) {
            case 0 -> a.greedy().selectedIds();
            case 1 -> a.exact().selectedIds();
            default -> parseField();
        };
        if (source.selected() != 2) {
            suiteField.setText(String.join(", ", suite));
        }
        syncChipsFromField();
        CoverageVerifier.Report report = new CoverageVerifier().verify(a.model(), suite);

        if (report.valid()) {
            banner.accent(Theme.GREEN);
            bannerTitle.setText("VALID: every requirement has a witness");
            bannerTitle.setForeground(Theme.GREEN);
            bannerDetail.setText(Format.set(suite) + " covers all " + report.requirementCount()
                    + " declared requirements" + (report.requirementCount() == 0 ? " (vacuously true for U = ∅)." : "."));
        } else {
            banner.accent(Theme.RED);
            bannerTitle.setText("REJECTED: " + reason(report));
            bannerTitle.setForeground(Theme.RED);
            List<String> problems = new ArrayList<>();
            if (!report.missing().isEmpty()) {
                problems.add("missing " + String.join(", ", report.missing()));
            }
            if (!report.unknownTests().isEmpty()) {
                problems.add("unknown test IDs " + String.join(", ", report.unknownTests()));
            }
            if (!report.duplicateTests().isEmpty()) {
                problems.add("listed twice " + String.join(", ", report.duplicateTests()));
            }
            bannerDetail.setText(Format.set(suite) + ": " + String.join("; ", problems) + ".");
        }

        coverage.set(report.coverageText(), report.missing().isEmpty() ? Theme.GREEN : Theme.RED, "requirements with a witness");
        percent.set(Format.percent(report.coverageRatio()), Theme.TEXT, "of the declared universe");
        size.set(String.valueOf(suite.size()), Theme.TEXT, "of " + a.model().testCount() + " tests");
        missing.set(String.valueOf(report.missing().size()), report.missing().isEmpty() ? Theme.TEXT : Theme.RED,
                report.missing().isEmpty() ? "none" : String.join(", ", report.missing()));

        witnessModel.setRowCount(0);
        report.witnesses().forEach((requirement, tests) -> witnessModel.addRow(new Object[] {
                requirement, tests.isEmpty() ? "–" : String.join(", ", tests), tests.isEmpty() ? "MISSING" : "covered"}));
    }

    private static String reason(CoverageVerifier.Report report) {
        if (!report.missing().isEmpty()) {
            int k = report.missing().size();
            return k + " requirement" + (k == 1 ? " has" : "s have") + " no witness";
        }
        if (!report.unknownTests().isEmpty()) {
            return "the suite names tests that do not exist";
        }
        return "the suite lists a test more than once";
    }

    private static final class MonoRenderer extends Ui.PaddedRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            setFont(Theme.MONO);
            return this;
        }
    }

    private static final class StatusRenderer extends Ui.PaddedRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            boolean bad = "MISSING".equals(value);
            setFont(Theme.LABEL);
            setForeground(bad ? Theme.RED : Theme.GREEN);
            return this;
        }
    }
}
