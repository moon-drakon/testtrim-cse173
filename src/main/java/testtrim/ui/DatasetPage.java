package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import testtrim.io.CsvWriter;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

final class DatasetPage extends Page {

    static final String NAV = "Dataset Manager";

    private final Navigator navigator;
    private final JList<SampleDatasets.Sample> samples = new JList<>(SampleDatasets.ALL.toArray(new SampleDatasets.Sample[0]));
    private final JTextField name = new JTextField();
    private final DefaultListModel<String> requirementModel = new DefaultListModel<>();
    private final DefaultListModel<String> testModel = new DefaultListModel<>();
    private final JList<String> requirementList = new JList<>(requirementModel);
    private final JList<String> testList = new JList<>(testModel);
    private final JTextArea preview = new JTextArea();
    private final JLabel status = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel counts = Ui.label(" ", Theme.SMALL, Theme.TEXT_FAINT);

    DatasetPage(AppState state, Navigator navigator, Runnable save) {
        super(state, NAV, "Load a sample, import a CSV file, or build a dataset by hand");
        this.navigator = navigator;

        samples.setCellRenderer(new SampleRenderer());
        samples.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        samples.setBackground(Theme.SURFACE);
        samples.setSelectedIndex(0);
        FlatButton load = FlatButton.primary("Load sample");
        load.addActionListener(e -> {
            if (samples.getSelectedValue() != null) {
                navigator.loadSample(samples.getSelectedValue());
            }
        });
        Card sampleCard = Card.titled("Sample datasets", load, Ui.scroll(samples));

        FlatButton open = FlatButton.secondary("Open CSV...");
        open.addActionListener(e -> navigator.openCsv());
        FlatButton saveButton = FlatButton.secondary("Save CSV...");
        saveButton.addActionListener(e -> save.run());
        FlatButton blank = FlatButton.ghost("New dataset");
        blank.addActionListener(e -> newDataset());
        Card fileCard = Card.titled("Files", Ui.stack(10, Ui.buttons(open, saveButton, blank),
                Ui.paragraph("Format: a header line \"requirements,R1,R2,...\" followed by one line per test, "
                        + "e.g. \"T1,R1,R3\". Lines starting with # are comments. Limits: "
                        + CoverageModel.MAX_TESTS + " tests, " + CoverageModel.MAX_REQUIREMENTS + " requirements.")));

        JPanel left = new JPanel(new BorderLayout(0, 14));
        left.setOpaque(false);
        left.setPreferredSize(new Dimension(360, 10));
        left.add(sampleCard, BorderLayout.CENTER);
        left.add(fileCard, BorderLayout.SOUTH);

        name.setFont(Theme.BASE);
        name.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER_STRONG), BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        name.addActionListener(e -> applyName());
        name.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                applyName();
            }
        });

        JPanel lists = new JPanel(new GridLayout(1, 2, 14, 0));
        lists.setOpaque(false);
        lists.add(listEditor("Requirements (U)", requirementList, true));
        lists.add(listEditor("Tests (T)", testList, false));

        JPanel nameRow = Ui.row(10);
        nameRow.add(Ui.label("Name", Theme.SMALL, Theme.TEXT_MUTED), BorderLayout.WEST);
        nameRow.add(name, BorderLayout.CENTER);
        nameRow.add(counts, BorderLayout.EAST);

        JPanel editorBody = new JPanel(new BorderLayout(0, 12));
        editorBody.setOpaque(false);
        editorBody.add(nameRow, BorderLayout.NORTH);
        editorBody.add(lists, BorderLayout.CENTER);
        editorBody.add(status, BorderLayout.SOUTH);
        FlatButton matrix = FlatButton.ghost("Edit coverage in matrix");
        matrix.addActionListener(e -> navigator.show(MatrixPage.NAV));
        Card editor = Card.titled("Dataset editor", matrix, editorBody);

        preview.setEditable(false);
        preview.setFont(Theme.MONO_SMALL);
        preview.setForeground(Theme.TEXT_MUTED);
        preview.setBackground(Theme.SURFACE);
        preview.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        Card previewCard = Card.titled("CSV preview", Ui.scroll(preview));
        previewCard.setPreferredSize(new Dimension(10, 210));

        JPanel right = new JPanel(new BorderLayout(0, 14));
        right.setOpaque(false);
        right.add(editor, BorderLayout.CENTER);
        right.add(previewCard, BorderLayout.SOUTH);

        JPanel body = new JPanel(new BorderLayout(14, 0));
        body.setOpaque(false);
        body.add(left, BorderLayout.WEST);
        body.add(right, BorderLayout.CENTER);
        setBody(body);
    }

    @Override
    String navLabel() {
        return NAV;
    }

    private JPanel listEditor(String title, JList<String> list, boolean requirements) {
        list.setFont(Theme.MONO);
        list.setFixedCellHeight(28);
        list.setBackground(Theme.SURFACE_RAISED);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        FlatButton add = FlatButton.secondary("Add");
        FlatButton rename = FlatButton.ghost("Rename");
        FlatButton remove = FlatButton.ghost("Remove");
        add.addActionListener(e -> addItem(requirements));
        rename.addActionListener(e -> renameItem(list.getSelectedValue(), requirements));
        remove.addActionListener(e -> removeItem(list.getSelectedValue(), requirements));

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setOpaque(false);
        panel.add(Ui.caption(title), BorderLayout.NORTH);
        javax.swing.JScrollPane scroll = Ui.scroll(list);
        scroll.getViewport().setBackground(Theme.SURFACE_RAISED);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(Ui.buttons(add, rename, remove), BorderLayout.SOUTH);
        return panel;
    }

    private void addItem(boolean requirement) {
        DatasetDraft draft = state.draft();
        String suggestion = requirement ? draft.nextRequirementId() : draft.nextTestId();
        String id = ask(requirement ? "New requirement ID" : "New test ID", suggestion);
        if (id != null) {
            run(d -> {
                if (requirement) {
                    d.addRequirement(id);
                } else {
                    d.addTest(id);
                }
            }, (requirement ? "Added requirement " : "Added test ") + id + ".");
        }
    }

    private void renameItem(String current, boolean requirement) {
        if (current == null) {
            showStatus("Select an item to rename.", Theme.AMBER);
            return;
        }
        String id = ask("Rename " + current + " to", current);
        if (id != null) {
            run(d -> {
                if (requirement) {
                    d.renameRequirement(current, id);
                } else {
                    d.renameTest(current, id);
                }
            }, "Renamed " + current + " to " + id + ".");
        }
    }

    private void removeItem(String current, boolean requirement) {
        if (current == null) {
            showStatus("Select an item to remove.", Theme.AMBER);
            return;
        }
        run(d -> {
            if (requirement) {
                d.removeRequirement(current);
            } else {
                d.removeTest(current);
            }
        }, "Removed " + current + ".");
    }

    private void newDataset() {
        if (!navigator.confirmDiscard("starting a new dataset")) {
            return;
        }
        try {
            state.load(DatasetDraft.blank().build(), "new dataset");
            showStatus("Started a blank dataset. Click matrix cells to declare coverage.", Theme.GREEN);
            navigator.show(MatrixPage.NAV);
        } catch (DatasetException e) {
            showStatus(e.getMessage(), Theme.RED);
        }
    }

    private void applyName() {
        String text = name.getText().trim();
        if (!text.isEmpty() && !text.equals(state.draft().name())) {
            run(d -> d.rename(text), "Renamed the dataset.");
        }
    }

    private String ask(String prompt, String initial) {
        Object answer = JOptionPane.showInputDialog(this, prompt, "TestTrim", JOptionPane.PLAIN_MESSAGE, null, null, initial);
        return answer == null ? null : answer.toString().trim();
    }

    private void run(AppState.Edit edit, String success) {
        try {
            state.edit(edit);
            showStatus(success, Theme.GREEN);
        } catch (DatasetException e) {
            showStatus(e.getMessage(), Theme.RED);
        }
    }

    private void showStatus(String text, java.awt.Color color) {
        status.setText(text);
        status.setForeground(color);
    }

    @Override
    void refresh(Analysis a) {
        CoverageModel model = a.model();
        name.setText(model.name());
        fill(requirementModel, requirementList, model.requirementIds());
        fill(testModel, testList, model.testIds());
        counts.setText(model.testCount() + "/" + CoverageModel.MAX_TESTS + " tests · "
                + model.requirementCount() + "/" + CoverageModel.MAX_REQUIREMENTS + " requirements");
        preview.setText(CsvWriter.format(model));
        preview.setCaretPosition(0);
    }

    private static void fill(DefaultListModel<String> model, JList<String> list, List<String> items) {
        String selected = list.getSelectedValue();
        model.clear();
        items.forEach(model::addElement);
        if (selected != null) {
            list.setSelectedValue(selected, true);
        }
    }

    void reportStatus(String text, boolean error) {
        showStatus(text, error ? Theme.RED : Theme.GREEN);
    }

    private static final class SampleRenderer extends JPanel implements ListCellRenderer<SampleDatasets.Sample> {
        private final JLabel title = Ui.label("", Theme.STRONG, Theme.TEXT);
        private final JTextArea description = Ui.paragraph("");

        SampleRenderer() {
            super(new BorderLayout(0, 3));
            setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
            description.setFont(Theme.SMALL);
            add(title, BorderLayout.NORTH);
            add(description, BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends SampleDatasets.Sample> list,
                SampleDatasets.Sample value, int index, boolean selected, boolean focus) {
            title.setText(value.title());
            description.setText(value.description());
            int width = Math.max(200, list.getWidth() - 24);
            description.setSize(width, Short.MAX_VALUE);
            setBackground(selected ? Theme.SURFACE_HOVER : Theme.SURFACE);
            title.setForeground(selected ? Theme.GREEN : Theme.TEXT);
            return this;
        }
    }
}
