package testtrim;

import java.awt.GraphicsEnvironment;
import java.nio.file.Path;
import javax.swing.SwingUtilities;
import testtrim.cli.CommandLineApp;
import testtrim.ui.MainFrame;
import testtrim.ui.ScreenshotTool;
import testtrim.ui.Theme;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("--capture")) {
            ScreenshotTool.capture(Path.of(args[1]));
            return;
        }
        if (args.length > 0 || GraphicsEnvironment.isHeadless()) {
            int code = new CommandLineApp(System.out, System.err).run(args);
            if (code != 0) {
                System.exit(code);
            }
            return;
        }
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            new MainFrame().setVisible(true);
        });
    }
}
