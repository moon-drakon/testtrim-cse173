package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

final class MatrixPage extends Page {

    static final String NAV = "Coverage Matrix";
    private static final int CELL_WIDTH = 46;

    private final MatrixModel matrixModel = new MatrixModel();
    private final RowHeaderModel rowModel = new RowHeaderModel();
    private final JTable matrix = new JTable(matrixModel);
    private final JTable rows = new JTable(rowModel);
    private final Segmented highlight = new Segmented("No highlight", "Greedy suite", "Exact suite");
    private final JLabel summary = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel feedback = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final Set<Integer> highlighted = new HashSet<>();
    private CoverageModel model;
    private long uncoverable;
    private int[] columnCounts = new int[0];

    MatrixPage(AppState state) {
        super(state, NAV, "The relation R ⊆ T × U as a Boolean matrix. Click a cell or use arrow keys and Space to edit.");
        addAction(highlight);
        highlight.onChange(index -> applyHighlight());

        Ui.styleTable(matrix);
        matrix.setRowHeight(34);
        matrix.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        matrix.setCellSelectionEnabled(true);
        matrix.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        matrix.setFocusable(true);
        Ui.showKeyboardFocus(matrix);
        matrix.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent event) {
                if (matrix.getSelectedRow() < 0 && matrix.getRowCount() > 0 && matrix.getColumnCount() > 0) {
                    matrix.changeSelection(0, 0, false, false);
                }
            }
        });
        Ui.bindKey(matrix, java.awt.event.KeyEvent.VK_SPACE, "toggle-cell", () -> {
            int row = matrix.getSelectedRow();
            int column = matrix.getSelectedColumn();
            if (row >= 0 && column >= 0) {
                toggle(row, column);
            }
        });
        matrix.setShowHorizontalLines(true);
        matrix.setShowVerticalLines(true);
        matrix.setIntercellSpacing(new Dimension(1, 1));
        matrix.setDefaultRenderer(Boolean.class, new CellRenderer());
        matrix.getTableHeader().setDefaultRenderer(new ColumnHeaderRenderer());
        matrix.getTableHeader().setPreferredSize(new Dimension(10, 48));
        matrix.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = matrix.rowAtPoint(e.getPoint());
                int column = matrix.columnAtPoint(e.getPoint());
                if (row >= 0 && column >= 0) {
                    toggle(row, column);
                }
            }
        });

        Ui.styleTable(rows);
        rows.setRowHeight(34);
        rows.setIntercellSpacing(new Dimension(0, 1));
        rows.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        rows.setRowSelectionAllowed(false);
        rows.setDefaultRenderer(Object.class, new RowHeaderRenderer());
        rows.getTableHeader().setPreferredSize(new Dimension(10, 48));
        rows.getColumnModel().getColumn(0).setPreferredWidth(92);
        rows.getColumnModel().getColumn(1).setPreferredWidth(64);
        rows.setPreferredScrollableViewportSize(new Dimension(156, 10));

        JScrollPane scroll = Ui.scroll(matrix);
        scroll.setRowHeaderView(rows);
        scroll.getRowHeader().setBackground(Theme.SURFACE);
        scroll.setCorner(JScrollPane.UPPER_LEFT_CORNER, rows.getTableHeader());

        JPanel legend = Ui.flow(16);
        legend.add(legendItem(Theme.GREEN, "covers"));
        legend.add(legendItem(Theme.TEXT_FAINT, "does not cover"));
        legend.add(legendItem(Theme.RED, "requirement no test covers"));
        legend.add(legendItem(Theme.AMBER, "highlighted suite"));

        JPanel footer = new JPanel(new GridLayout(3, 1, 0, 6));
        footer.setOpaque(false);
        footer.add(summary);
        footer.add(legend);
        footer.add(feedback);

        Card card = new Card(new BorderLayout(0, 14));
        card.add(scroll, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);
        setBody(card);
    }

    @Override
    String navLabel() {
        return NAV;
    }

    private static JComponent legendItem(Color color, String text) {
        JPanel item = Ui.flow(6);
        JComponent swatch = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(color);
                g2.fillRoundRect(0, 2, 12, 12, 4, 4);
                g2.dispose();
            }
        };
        swatch.setPreferredSize(new Dimension(12, 16));
        item.add(swatch);
        item.add(Ui.label(text, Theme.SMALL, Theme.TEXT_MUTED));
        return item;
    }

    private void toggle(int row, int column) {
        String test = model.testId(row);
        String requirement = model.requirementId(column);
        boolean had = model.covers(row, column);
        try {
            state.edit(d -> d.toggle(test, requirement));
            feedback.setText((had ? "Removed " : "Added ") + "(" + test + ", " + requirement + ")"
                    + (had ? " from R. " : " to R. ") + "Both algorithms re-ran on the new relation.");
            feedback.setForeground(Theme.TEXT_MUTED);
        } catch (DatasetException e) {
            feedback.setText(e.getMessage());
            feedback.setForeground(Theme.RED);
        }
    }

    private void applyHighlight() {
        highlighted.clear();
        Analysis a = state.analysis();
        if (a != null) {
            if (highlight.selected() == 1) {
                highlighted.addAll(a.greedy().selectedIndices());
            } else if (highlight.selected() == 2) {
                highlighted.addAll(a.exact().selectedIndices());
            }
        }
        matrix.repaint();
        rows.repaint();
    }

    @Override
    void refresh(Analysis a) {
        int selectedRow = matrix.getSelectedRow();
        int selectedColumn = matrix.getSelectedColumn();
        boolean newColumns = model == null || !model.requirementIds().equals(a.model().requirementIds());
        model = a.model();
        uncoverable = model.universeMask() & ~model.coverableMask();
        columnCounts = new int[model.requirementCount()];
        for (int i = 0; i < model.testCount(); i++) {
            for (int j = 0; j < model.requirementCount(); j++) {
                if (model.covers(i, j)) {
                    columnCounts[j]++;
                }
            }
        }
        if (newColumns) {
            matrixModel.fireTableStructureChanged();
            for (int j = 0; j < matrix.getColumnCount(); j++) {
                TableColumn column = matrix.getColumnModel().getColumn(j);
                column.setPreferredWidth(CELL_WIDTH);
                column.setMinWidth(CELL_WIDTH);
                column.setMaxWidth(CELL_WIDTH);
            }
        } else {
            matrixModel.fireTableDataChanged();
        }
        rowModel.fireTableDataChanged();
        if (selectedRow >= 0 && selectedRow < matrix.getRowCount()
                && selectedColumn >= 0 && selectedColumn < matrix.getColumnCount()) {
            matrix.changeSelection(selectedRow, selectedColumn, false, false);
        }
        int cells = model.testCount() * model.requirementCount();
        String density = cells == 0 ? "0.0%" : String.format(Locale.ROOT, "%.1f%%", 100.0 * model.relationSize() / cells);
        summary.setText("|T| = " + model.testCount() + "   |U| = " + model.requirementCount() + "   |R| = "
                + model.relationSize() + " of " + cells + " cells (density " + density + ")   Uncoverable: "
                + (uncoverable == 0 ? "none" : String.join(", ", model.requirementsIn(uncoverable))));
        applyHighlight();
    }

    private final class MatrixModel extends AbstractTableModel {
        @Override
        public int getRowCount() {
            return model == null ? 0 : model.testCount();
        }

        @Override
        public int getColumnCount() {
            return model == null ? 0 : model.requirementCount();
        }

        @Override
        public String getColumnName(int column) {
            return model.requirementId(column);
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return Boolean.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            return model.covers(row, column);
        }
    }

    private final class RowHeaderModel extends AbstractTableModel {
        @Override
        public int getRowCount() {
            return model == null ? 0 : model.testCount();
        }

        @Override
        public int getColumnCount() {
            return 2;
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? "Test" : "|C(t)|";
        }

        @Override
        public Object getValueAt(int row, int column) {
            return column == 0 ? model.testId(row) : Long.bitCount(model.mask(row));
        }
    }

    private final class CellRenderer extends JComponent implements TableCellRenderer {
        private boolean covered;
        private boolean rowHighlighted;
        private boolean columnUncoverable;
        private boolean cellFocused;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            cellFocused = focus;
            covered = Boolean.TRUE.equals(value);
            rowHighlighted = highlighted.contains(row);
            columnUncoverable = (uncoverable >>> column & 1L) != 0;
            setToolTipText(model.testId(row) + (covered ? " covers " : " does not cover ") + model.requirementId(column));
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color background = columnUncoverable ? Theme.RED_SOFT : rowHighlighted ? Theme.AMBER_SOFT : Theme.SURFACE;
            g2.setColor(background);
            g2.fillRect(0, 0, getWidth(), getHeight());
            if (cellFocused) {
                g2.setColor(Theme.GREEN);
                g2.drawRect(1, 1, getWidth() - 3, getHeight() - 3);
            }
            int size = 14;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;
            if (covered) {
                boolean dim = !highlighted.isEmpty() && !rowHighlighted;
                g2.setColor(dim ? Theme.mix(Theme.GREEN, Theme.SURFACE, 0.6) : Theme.GREEN);
                g2.fillRoundRect(x, y, size, size, 5, 5);
            } else {
                g2.setColor(Theme.BORDER_STRONG);
                g2.fillOval(getWidth() / 2 - 2, getHeight() / 2 - 2, 4, 4);
            }
            g2.dispose();
        }
    }

    private final class RowHeaderRenderer extends Ui.PaddedRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            setFont(column == 0 ? Theme.MONO : Theme.MONO_SMALL);
            boolean lit = highlighted.contains(row);
            setBackground(lit ? Theme.AMBER_SOFT : Theme.SURFACE);
            setForeground(column == 0 ? (lit ? Theme.AMBER : Theme.TEXT) : Theme.TEXT_MUTED);
            return this;
        }
    }

    private final class ColumnHeaderRenderer extends JPanel implements TableCellRenderer {
        private final JLabel id = new JLabel("", SwingConstants.CENTER);
        private final JLabel count = new JLabel("", SwingConstants.CENTER);

        ColumnHeaderRenderer() {
            super(new GridLayout(2, 1));
            id.setFont(Theme.MONO_SMALL);
            count.setFont(Theme.SMALL);
            add(id);
            add(count);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 1, Theme.BORDER),
                    BorderFactory.createEmptyBorder(6, 0, 6, 0)));
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            boolean bad = (uncoverable >>> column & 1L) != 0;
            id.setText(String.valueOf(value));
            id.setForeground(bad ? Theme.RED : Theme.TEXT);
            count.setText(column < columnCounts.length ? String.valueOf(columnCounts[column]) : "");
            count.setForeground(bad ? Theme.RED : Theme.TEXT_FAINT);
            setBackground(Theme.SURFACE_RAISED);
            setToolTipText(value + " is covered by " + (column < columnCounts.length ? columnCounts[column] : 0) + " test(s)");
            return this;
        }
    }
}
