package testtrim.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.metal.DefaultMetalTheme;
import javax.swing.plaf.metal.MetalLookAndFeel;

public final class Theme {

    public static final Color BACKGROUND = new Color(0x121417);
    public static final Color SIDEBAR = new Color(0x0D0F12);
    public static final Color SURFACE = new Color(0x1A1D21);
    public static final Color SURFACE_RAISED = new Color(0x22262B);
    public static final Color SURFACE_HOVER = new Color(0x2A2F35);
    public static final Color BORDER = new Color(0x2C3137);
    public static final Color BORDER_STRONG = new Color(0x3A4048);
    public static final Color TEXT = new Color(0xE6E8EB);
    public static final Color TEXT_MUTED = new Color(0x9AA2AD);
    public static final Color TEXT_FAINT = new Color(0x929CA8);
    public static final Color GREEN = new Color(0x3FB97F);
    public static final Color GREEN_DEEP = new Color(0x0C2318);
    public static final Color GREEN_SOFT = new Color(0x173A2A);
    public static final Color AMBER = new Color(0xE2A33C);
    public static final Color AMBER_SOFT = new Color(0x3A2C14);
    public static final Color RED = new Color(0xE5604F);
    public static final Color RED_SOFT = new Color(0x3B1D1A);
    public static final Color NEUTRAL_BAR = new Color(0x56606B);

    public static final Font BASE;
    public static final Font SMALL;
    public static final Font LABEL;
    public static final Font STRONG;
    public static final Font TITLE;
    public static final Font HEADING;
    public static final Font METRIC;
    public static final Font MONO;
    public static final Font MONO_SMALL;

    static {
        Set<String> families = GraphicsEnvironment.isHeadless() ? Set.of()
                : new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getAvailableFontFamilyNames()));
        String sans = pick(families, "Segoe UI", "Inter", "SF Pro Text", "Helvetica Neue", "Noto Sans", Font.DIALOG);
        String mono = pick(families, "Cascadia Mono", "JetBrains Mono", "Consolas", "Menlo", Font.MONOSPACED);
        // Segoe UI has no ⊆, ∀ or ∃; Segoe UI Symbol does, with the same Latin glyphs.
        String text = families.contains("Segoe UI Symbol") && sans.equals("Segoe UI") ? "Segoe UI Symbol" : sans;
        BASE = new Font(text, Font.PLAIN, 13);
        SMALL = new Font(text, Font.PLAIN, 12);
        LABEL = new Font(sans, Font.BOLD, 11);
        STRONG = new Font(sans, Font.BOLD, 13);
        HEADING = new Font(sans, Font.BOLD, 15);
        TITLE = new Font(sans, Font.BOLD, 22);
        METRIC = new Font(sans, Font.BOLD, 26);
        MONO = new Font(mono, Font.PLAIN, 13);
        MONO_SMALL = new Font(mono, Font.PLAIN, 12);
    }

    private Theme() {
    }

    private static String pick(Set<String> available, String... candidates) {
        for (String candidate : candidates) {
            if (available.contains(candidate)) {
                return candidate;
            }
        }
        return candidates[candidates.length - 1];
    }

    public static Color mix(Color a, Color b, double t) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    public static void install() {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        MetalLookAndFeel.setCurrentTheme(new DarkMetal());
        try {
            UIManager.setLookAndFeel(new MetalLookAndFeel());
        } catch (UnsupportedLookAndFeelException e) {
            throw new IllegalStateException(e);
        }
        UIManager.put("Panel.background", BACKGROUND);
        UIManager.put("OptionPane.background", SURFACE);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("Viewport.background", SURFACE);
        UIManager.put("ScrollPane.background", SURFACE);
        UIManager.put("ToolTip.background", SURFACE_HOVER);
        UIManager.put("ToolTip.foreground", TEXT);
        UIManager.put("ToolTip.border", BorderFactory.createEmptyBorder(6, 8, 6, 8));
        UIManager.put("ToolTip.font", SMALL);
        UIManager.put("TextField.background", SURFACE_RAISED);
        UIManager.put("TextField.foreground", TEXT);
        UIManager.put("TextField.caretForeground", TEXT);
        UIManager.put("TextField.selectionBackground", GREEN_SOFT);
        UIManager.put("TextField.selectionForeground", TEXT);
        UIManager.put("TextArea.background", SURFACE);
        UIManager.put("TextArea.foreground", TEXT);
        UIManager.put("List.background", SURFACE);
        UIManager.put("List.foreground", TEXT);
        UIManager.put("List.selectionBackground", GREEN_SOFT);
        UIManager.put("List.selectionForeground", TEXT);
        UIManager.put("Table.background", SURFACE);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.selectionBackground", GREEN_SOFT);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("Table.gridColor", BORDER);
        UIManager.put("Table.focusCellHighlightBorder", BorderFactory.createEmptyBorder());
        UIManager.put("SplitPane.background", BACKGROUND);
    }

    private static final class DarkMetal extends DefaultMetalTheme {
        private final FontUIResource control = new FontUIResource(BASE);
        private final FontUIResource small = new FontUIResource(SMALL);

        @Override
        public String getName() {
            return "TestTrim Dark";
        }

        @Override
        protected ColorUIResource getPrimary1() {
            return new ColorUIResource(GREEN);
        }

        @Override
        protected ColorUIResource getPrimary2() {
            return new ColorUIResource(new Color(0x2C7A55));
        }

        @Override
        protected ColorUIResource getPrimary3() {
            return new ColorUIResource(GREEN_SOFT);
        }

        @Override
        protected ColorUIResource getSecondary1() {
            return new ColorUIResource(BORDER_STRONG);
        }

        @Override
        protected ColorUIResource getSecondary2() {
            return new ColorUIResource(BORDER);
        }

        @Override
        protected ColorUIResource getSecondary3() {
            return new ColorUIResource(SURFACE);
        }

        @Override
        protected ColorUIResource getBlack() {
            return new ColorUIResource(TEXT);
        }

        @Override
        protected ColorUIResource getWhite() {
            return new ColorUIResource(SURFACE_RAISED);
        }

        @Override
        public FontUIResource getControlTextFont() {
            return control;
        }

        @Override
        public FontUIResource getSystemTextFont() {
            return control;
        }

        @Override
        public FontUIResource getUserTextFont() {
            return control;
        }

        @Override
        public FontUIResource getMenuTextFont() {
            return control;
        }

        @Override
        public FontUIResource getWindowTitleFont() {
            return control;
        }

        @Override
        public FontUIResource getSubTextFont() {
            return small;
        }
    }
}
