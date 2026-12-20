package testtrim.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import testtrim.io.CsvLoader;
import testtrim.io.CsvWriter;
import testtrim.io.SampleDatasets;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

public final class MainFrame extends JFrame implements Navigator {

    private final AppState state = new AppState();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, NavItem> nav = new LinkedHashMap<>();
    private final Map<String, Page> pages = new LinkedHashMap<>();
    private final JLabel datasetName = Ui.label(" ", Theme.STRONG, Theme.TEXT);
    private final JLabel datasetSize = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel datasetStatus = Ui.label(" ", Theme.SMALL, Theme.TEXT_MUTED);
    private final JLabel datasetMode = Ui.label(" ", Theme.SMALL, Theme.TEXT_FAINT);
    private final DatasetPage datasetPage;
    private final TestingLabPage testingLab;
    private boolean closing;

    public MainFrame() {
        super("TestTrim");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (!closing && confirmDiscard("closing TestTrim")) {
                    closing = true;
                    testingLab.shutdown(() -> {
                        dispose();
                        System.exit(0);
                    });
                }
            }
        });
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(Math.min(720, usable.width), Math.min(480, usable.height)));
        setSize(Math.min(1400, usable.width), Math.min(880, usable.height));
        setLocationRelativeTo(null);

        datasetPage = new DatasetPage(state, this, this::saveCsv);
        testingLab = new TestingLabPage(state, this);
        Map<String, List<Page>> groups = new LinkedHashMap<>();
        groups.put("Mathematics Lab", List.of(
                new DashboardPage(state, this),
                datasetPage,
                new MatrixPage(state),
                new ComparisonPage(state),
                new AnalysisPage(state),
                new VerificationPage(state)));
        groups.put("Real Testing Lab", List.of(testingLab));
        groups.put("Algorithm Research Lab", List.of(new ResearchLabPage(state)));

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(Theme.SIDEBAR);
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER),
                BorderFactory.createEmptyBorder(24, 14, 20, 14)));
        sidebar.setPreferredSize(new Dimension(236, 10));

        JLabel brand = Ui.label("TestTrim", Theme.TITLE, Theme.TEXT);
        JLabel tagline = Ui.label("Set cover test-suite minimizer", Theme.SMALL, Theme.TEXT_FAINT);
        JPanel brandBox = Ui.stack(2, brand, tagline);
        brandBox.setBorder(BorderFactory.createEmptyBorder(0, 10, 24, 0));
        brandBox.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(brandBox);

        int index = 1;
        for (Map.Entry<String, List<Page>> group : groups.entrySet()) {
            JLabel heading = Ui.caption(group.getKey());
            heading.setBorder(BorderFactory.createEmptyBorder(index == 1 ? 0 : 14, 12, 6, 0));
            heading.setAlignmentX(LEFT_ALIGNMENT);
            sidebar.add(heading);
            for (Page page : group.getValue()) {
                pages.put(page.navLabel(), page);
                content.add(page, page.navLabel());
                NavItem item = new NavItem(String.valueOf(index), page.navLabel());
                item.setAlignmentX(LEFT_ALIGNMENT);
                item.setToolTipText(page.navLabel() + " (Ctrl+" + index + ")");
                nav.put(page.navLabel(), item);
                sidebar.add(item);
                sidebar.add(Box.createVerticalStrut(2));
                bindShortcut(index, page.navLabel());
                index++;
            }
        }
        sidebar.add(Box.createVerticalGlue());

        Card datasetCard = new Card(new BorderLayout(0, 4));
        datasetCard.fill(Theme.SURFACE).setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        datasetCard.add(Ui.caption("Loaded dataset"), BorderLayout.NORTH);
        datasetCard.add(Ui.stack(3, datasetName, datasetSize, datasetStatus, datasetMode), BorderLayout.CENTER);
        datasetCard.setAlignmentX(LEFT_ALIGNMENT);
        datasetCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 130));
        sidebar.add(datasetCard);

        content.setBackground(Theme.BACKGROUND);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BACKGROUND);
        root.add(sidebar, BorderLayout.WEST);
        root.add(content, BorderLayout.CENTER);
        root.setPreferredSize(new Dimension(1180, 700));
        setContentPane(Ui.scroll(root));

        state.onChange(this::updateSidebar);
        loadSample(SampleDatasets.ALL.get(0));
        show(DashboardPage.NAV);
    }

    Page page(String navLabel) {
        return pages.get(navLabel);
    }

    @Override
    public void show(String navLabel) {
        cards.show(content, navLabel);
        nav.forEach((label, item) -> item.setSelected(label.equals(navLabel)));
        NavItem active = nav.get(navLabel);
        active.scrollRectToVisible(new Rectangle(active.getSize()));
        Component owner = getFocusOwner();
        if (owner == null || owner instanceof NavItem) {
            nav.get(navLabel).requestFocusInWindow();
        }
    }

    private void bindShortcut(int index, String navLabel) {
        if (index > 9) {
            return;
        }
        String key = "nav-" + index;
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_0 + index, InputEvent.CTRL_DOWN_MASK), key);
        getRootPane().getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                MainFrame.this.show(navLabel);
                nav.get(navLabel).requestFocusInWindow();
            }
        });
    }

    @Override
    public boolean confirmDiscard(String action) {
        if (!state.dirty()) {
            return true;
        }
        Object[] options = {"Save...", "Discard changes", "Cancel"};
        int answer = JOptionPane.showOptionDialog(this,
                "The dataset \"" + state.model().name() + "\" has unsaved changes.\nSave them before " + action + "?",
                "Unsaved changes", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        return switch (answer) {
            case 0 -> saveCsv();
            case 1 -> true;
            default -> false;
        };
    }

    @Override
    public void loadMeasured(CoverageModel model, String source) {
        if (!confirmDiscard("opening the measured matrix")) {
            return;
        }
        state.load(model, source, AppState.Mode.MEASURED);
        show(DashboardPage.NAV);
    }

    @Override
    public void loadSample(SampleDatasets.Sample sample) {
        if (!confirmDiscard("loading " + sample.title())) {
            return;
        }
        try {
            state.load(SampleDatasets.load(sample), "sample: " + sample.title());
        } catch (IOException | DatasetException e) {
            error("Cannot load sample " + sample.file(), e.getMessage());
        }
    }

    @Override
    public void openCsv() {
        if (!confirmDiscard("opening another file")) {
            return;
        }
        FileDialog dialog = new FileDialog(this, "Open coverage CSV", FileDialog.LOAD);
        dialog.setFilenameFilter((dir, name) -> name.toLowerCase().endsWith(".csv"));
        dialog.setFile("*.csv");
        dialog.setVisible(true);
        if (dialog.getFile() == null) {
            return;
        }
        Path path = new File(dialog.getDirectory(), dialog.getFile()).toPath();
        try {
            CoverageModel model = CsvLoader.load(path);
            state.load(model, "file: " + path.getFileName());
            datasetPage.reportStatus("Loaded " + path.getFileName() + ".", false);
        } catch (DatasetException e) {
            error("The file could not be loaded", path.getFileName() + "\n\n" + e.getMessage());
        } catch (IOException e) {
            error("The file could not be read", e.getMessage());
        }
    }

    private boolean saveCsv() {
        Path path = saveMatrix(state.model(), "Save coverage CSV");
        if (path == null) {
            return false;
        }
        state.markSaved("file: " + path.getFileName());
        datasetPage.reportStatus("Saved " + path.getFileName() + ".", false);
        return true;
    }

    @Override
    public void exportMeasured(CoverageModel model) {
        Path path = saveMatrix(model, "Export measured coverage matrix");
        if (path != null) {
            testingLab.matrixExported(path.getFileName().toString());
        }
    }

    private Path saveMatrix(CoverageModel model, String title) {
        FileDialog dialog = new FileDialog(this, title, FileDialog.SAVE);
        dialog.setFile(model.name() + ".csv");
        dialog.setVisible(true);
        String chosen = dialog.getFile();
        if (chosen == null) {
            return null;
        }
        boolean hasExtension = chosen.toLowerCase(java.util.Locale.ROOT).endsWith(".csv");
        Path path = new File(dialog.getDirectory(), hasExtension ? chosen : chosen + ".csv").toPath();
        if (!hasExtension && java.nio.file.Files.exists(path)
                && JOptionPane.showConfirmDialog(this, "Replace " + path.getFileName() + "?",
                        "Replace CSV", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
            return null;
        }
        try {
            CsvWriter.write(model, path);
            return path;
        } catch (IOException e) {
            error("The file could not be saved", e.getMessage());
            return null;
        }
    }

    private void error(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    private void updateSidebar() {
        Analysis a = state.analysis();
        datasetName.setText(a.model().name());
        datasetSize.setText(a.model().testCount() + " tests · " + a.model().requirementCount() + " requirements");
        boolean ok = a.feasible();
        datasetStatus.setText(ok ? "Feasible · minimum " + a.exact().size() : "Infeasible · " + a.exact().uncoverable().size() + " uncoverable");
        datasetStatus.setForeground(ok ? Theme.GREEN : Theme.RED);
        datasetMode.setText(state.mode().label + (state.dirty() ? " · unsaved" : ""));
        datasetMode.setForeground(state.dirty() ? Theme.AMBER : Theme.TEXT_FAINT);
    }

    private final class NavItem extends JComponent {
        private final String number;
        private final String label;
        private boolean selected;
        private boolean hover;

        NavItem(String number, String label) {
            this.number = number;
            this.label = label;
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setFocusable(true);
            addKeyListener(new KeyAdapter() {
                @Override
                public void keyPressed(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_SPACE) {
                        MainFrame.this.show(label);
                    }
                }
            });
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
            setPreferredSize(new Dimension(200, 38));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    MainFrame.this.show(label);
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    repaint();
                }
            });
        }

        void setSelected(boolean value) {
            selected = value;
            repaint();
        }

        @Override
        public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) {
                accessibleContext = new AccessibleJComponent() {
                    @Override
                    public AccessibleRole getAccessibleRole() {
                        return AccessibleRole.PUSH_BUTTON;
                    }
                };
                accessibleContext.setAccessibleName(label);
            }
            return accessibleContext;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (selected || hover) {
                g2.setColor(selected ? Theme.SURFACE_RAISED : Theme.SURFACE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            }
            if (selected) {
                g2.setColor(Theme.GREEN);
                g2.fillRoundRect(0, 9, 3, getHeight() - 18, 3, 3);
            }
            if (isFocusOwner()) {
                g2.setColor(Theme.BORDER_STRONG);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
            }
            g2.setFont(Theme.MONO_SMALL);
            FontMetrics mono = g2.getFontMetrics();
            int baseline = (getHeight() - mono.getHeight()) / 2 + mono.getAscent();
            g2.setColor(selected ? Theme.GREEN : Theme.TEXT_FAINT);
            g2.drawString(number, 14, baseline);
            g2.setFont(selected ? Theme.STRONG : Theme.BASE);
            FontMetrics text = g2.getFontMetrics();
            g2.setColor(selected ? Theme.TEXT : hover ? Theme.TEXT : Theme.TEXT_MUTED);
            g2.drawString(label, 44, (getHeight() - text.getHeight()) / 2 + text.getAscent());
            g2.dispose();
        }
    }
}
