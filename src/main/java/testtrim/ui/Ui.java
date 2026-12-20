package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;

final class Ui {

    private Ui() {
    }

    static JLabel label(String text, Font font, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    static JLabel caption(String text) {
        return label(text.toUpperCase(), Theme.LABEL, Theme.TEXT_FAINT);
    }

    static JTextArea paragraph(String text) {
        JTextArea area = new JTextArea(text);
        area.setFont(Theme.BASE);
        area.setForeground(Theme.TEXT_MUTED);
        area.setOpaque(false);
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder());
        return area;
    }

    static JPanel row(int gap) {
        JPanel panel = new JPanel(new BorderLayout(gap, 0));
        panel.setOpaque(false);
        return panel;
    }

    static JPanel flow(int gap) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, gap, 0));
        panel.setOpaque(false);
        return panel;
    }

    static JPanel wrap(int hgap, int vgap) {
        JPanel panel = new JPanel(new WrapLayout(hgap, vgap));
        panel.setOpaque(false);
        return panel;
    }

    static JPanel stack(int gap, JComponent... children) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        for (int i = 0; i < children.length; i++) {
            if (i > 0) {
                panel.add(Box.createVerticalStrut(gap));
            }
            children[i].setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(children[i]);
        }
        return panel;
    }

    static JPanel buttons(JButton... buttons) {
        JPanel panel = flow(8);
        panel.setBorder(BorderFactory.createEmptyBorder(0, -8, 0, 0));
        for (JButton button : buttons) {
            panel.add(button);
        }
        return panel;
    }

    static JScrollPane scroll(Component view) {
        JScrollPane pane = new JScrollPane(view);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.setViewportBorder(null);
        pane.getViewport().setBackground(Theme.SURFACE);
        pane.setBackground(Theme.SURFACE);
        pane.getVerticalScrollBar().setUI(new DarkScrollBar());
        pane.getHorizontalScrollBar().setUI(new DarkScrollBar());
        pane.getVerticalScrollBar().setUnitIncrement(16);
        pane.getHorizontalScrollBar().setUnitIncrement(16);
        pane.setCorner(JScrollPane.UPPER_LEFT_CORNER, filler(Theme.SURFACE_RAISED));
        pane.setCorner(JScrollPane.UPPER_RIGHT_CORNER, filler(Theme.SURFACE_RAISED));
        pane.setCorner(JScrollPane.LOWER_RIGHT_CORNER, filler(Theme.SURFACE));
        pane.setCorner(JScrollPane.LOWER_LEFT_CORNER, filler(Theme.SURFACE));
        return pane;
    }

    private static JComponent filler(Color color) {
        JPanel panel = new JPanel();
        panel.setBackground(color);
        return panel;
    }

    static void bindKey(JComponent component, int key, String name, Runnable action) {
        component.getInputMap(JComponent.WHEN_FOCUSED)
                .put(javax.swing.KeyStroke.getKeyStroke(key, 0), name);
        component.getActionMap().put(name, new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent event) {
                if (component.isEnabled()) {
                    action.run();
                }
            }
        });
    }

    static void showKeyboardFocus(JComponent component) {
        component.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent event) {
                component.scrollRectToVisible(new java.awt.Rectangle(component.getSize()));
                component.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent event) {
                component.repaint();
            }
        });
    }

    static void styleTable(JTable table) {
        table.setFont(Theme.BASE);
        table.setRowHeight(30);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(Theme.BORDER);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);
        table.setBackground(Theme.SURFACE);
        table.setForeground(Theme.TEXT);
        table.setSelectionBackground(Theme.GREEN_SOFT);
        table.setSelectionForeground(Theme.TEXT);
        table.setFocusable(false);
        JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new HeaderRenderer());
        header.setBackground(Theme.SURFACE_RAISED);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 32));
        table.setDefaultRenderer(Object.class, new PaddedRenderer());
        table.setDefaultRenderer(Integer.class, new PaddedRenderer());
    }

    /**
     * Fixed columns get exactly {@code widths[i]} pixels; a width of 0 marks a flexible column that takes the rest.
     * Cells show their full text as a tooltip, so a truncated value can still be read.
     */
    static JTable dataTable(TableModel model, int... widths) {
        JTable table = new JTable(model) {
            @Override
            public String getToolTipText(MouseEvent e) {
                int row = rowAtPoint(e.getPoint());
                int column = columnAtPoint(e.getPoint());
                if (row < 0 || column < 0) {
                    return null;
                }
                Object value = getValueAt(row, column);
                return value == null || value.toString().isEmpty() ? null : value.toString();
            }
        };
        styleTable(table);
        table.setFocusable(true);
        Ui.showKeyboardFocus(table);
        if (java.util.Arrays.stream(widths).filter(width -> width > 0).sum() >= 450) {
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        }
        for (int i = 0; i < widths.length; i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            if (widths[i] > 0) {
                column.setMinWidth(widths[i]);
                column.setPreferredWidth(widths[i]);
                column.setMaxWidth(widths[i] * 2);
            } else {
                column.setPreferredWidth(table.getAutoResizeMode() == JTable.AUTO_RESIZE_OFF ? 170 : 400);
            }
        }
        return table;
    }

    static class PaddedRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            setFont(value instanceof Number ? Theme.MONO : Theme.BASE);
            setHorizontalAlignment(SwingConstants.LEFT);
            if (!selected) {
                setBackground(Theme.SURFACE);
                setForeground(Theme.TEXT);
            }
            return this;
        }
    }

    static final class HeaderRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, false, false, row, column);
            setFont(Theme.LABEL);
            setForeground(Theme.TEXT_MUTED);
            setBackground(Theme.SURFACE_RAISED);
            setHorizontalAlignment(SwingConstants.LEFT);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                    BorderFactory.createEmptyBorder(0, 12, 0, 12)));
            setText(value == null ? "" : value.toString());
            return this;
        }
    }

    static final class DarkScrollBar extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = Theme.BORDER_STRONG;
            trackColor = Theme.SURFACE;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return zeroButton();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return zeroButton();
        }

        private static JButton zeroButton() {
            JButton button = new JButton();
            button.setPreferredSize(new Dimension(0, 0));
            button.setMinimumSize(new Dimension(0, 0));
            button.setMaximumSize(new Dimension(0, 0));
            return button;
        }

        @Override
        public Dimension getPreferredSize(JComponent c) {
            return scrollbar.getOrientation() == JScrollBar.VERTICAL ? new Dimension(10, 0) : new Dimension(0, 10);
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, java.awt.Rectangle bounds) {
            g.setColor(trackColor);
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, java.awt.Rectangle bounds) {
            if (bounds.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(isThumbRollover() ? Theme.TEXT_FAINT : thumbColor);
            g2.fillRoundRect(bounds.x + 2, bounds.y + 2, bounds.width - 4, bounds.height - 4, 6, 6);
            g2.dispose();
        }
    }

    /** FlowLayout that reports the height it needs when its children wrap onto several lines. */
    static final class WrapLayout extends FlowLayout {
        WrapLayout(int hgap, int vgap) {
            super(FlowLayout.LEFT, hgap, vgap);
        }

        @Override
        public Dimension preferredLayoutSize(Container target) {
            return size(target, true);
        }

        @Override
        public Dimension minimumLayoutSize(Container target) {
            Dimension size = size(target, false);
            size.width -= getHgap() + 1;
            return size;
        }

        private Dimension size(Container target, boolean preferred) {
            synchronized (target.getTreeLock()) {
                int available = target.getWidth();
                Container parent = target.getParent();
                if (available == 0 && parent != null) {
                    available = parent.getWidth();
                }
                if (available == 0) {
                    available = Integer.MAX_VALUE;
                }
                Insets insets = target.getInsets();
                int maxWidth = available - insets.left - insets.right - getHgap() * 2;
                int width = 0;
                int height = 0;
                int rowWidth = 0;
                int rowHeight = 0;
                for (Component child : target.getComponents()) {
                    if (!child.isVisible()) {
                        continue;
                    }
                    Dimension d = preferred ? child.getPreferredSize() : child.getMinimumSize();
                    if (rowWidth + d.width > maxWidth && rowWidth > 0) {
                        width = Math.max(width, rowWidth);
                        height += rowHeight + getVgap();
                        rowWidth = 0;
                        rowHeight = 0;
                    }
                    rowWidth += d.width + getHgap();
                    rowHeight = Math.max(rowHeight, d.height);
                }
                width = Math.max(width, rowWidth);
                height += rowHeight;
                return new Dimension(width + insets.left + insets.right,
                        height + insets.top + insets.bottom + getVgap());
            }
        }
    }
}
