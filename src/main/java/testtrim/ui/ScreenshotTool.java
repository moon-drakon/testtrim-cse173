package testtrim.ui;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import testtrim.lab.ExampleProject;
import testtrim.io.SampleDatasets;

/** Renders each page of the running application to PNG files for the documentation. */
public final class ScreenshotTool {

    private ScreenshotTool() {
    }

    public static void capture(Path directory) throws Exception {
        Files.createDirectories(directory);
        MainFrame[] holder = new MainFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            Theme.install();
            holder[0] = new MainFrame();
            holder[0].setVisible(true);
        });
        MainFrame frame = holder[0];
        try {
            capturePages(frame, directory);
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                TestingLabPage lab = (TestingLabPage) frame.page(TestingLabPage.NAV);
                lab.shutdown(frame::dispose);
            });
        }
    }

    private static void capturePages(MainFrame frame, Path directory) throws Exception {
        shot(frame, directory, "01-dashboard.png", () -> frame.show(DashboardPage.NAV));
        shot(frame, directory, "02-dataset-manager.png", () -> frame.show(DatasetPage.NAV));
        shot(frame, directory, "03-coverage-matrix.png", () -> frame.show(MatrixPage.NAV));
        shot(frame, directory, "04-algorithm-comparison.png", () -> frame.show(ComparisonPage.NAV));
        shot(frame, directory, "05-mathematical-analysis.png", () -> frame.show(AnalysisPage.NAV));
        shot(frame, directory, "06-verification.png", () -> frame.show(VerificationPage.NAV));
        shot(frame, directory, "07-verification-tampered.png", () -> {
            frame.show(VerificationPage.NAV);
            ((VerificationPage) frame.page(VerificationPage.NAV)).verifyCustom("T3");
        });
        shot(frame, directory, "08-infeasible.png", () -> {
            frame.loadSample(SampleDatasets.ALL.stream().filter(s -> s.file().equals("infeasible.csv")).findFirst().orElseThrow());
            frame.show(DashboardPage.NAV);
        });
        TestingLabPage lab = (TestingLabPage) frame.page(TestingLabPage.NAV);
        SwingUtilities.invokeAndWait(() -> frame.loadSample(SampleDatasets.ALL.get(0)));
        awaitWorker(() -> {
            frame.show(TestingLabPage.NAV);
            return lab.start(ExampleProject.CHECKOUT_DEFECT);
        });
        shot(frame, directory, "09-testing-lab-blocked.png", () -> lab.showView(0));
        awaitWorker(() -> lab.start(ExampleProject.CHECKOUT));
        shot(frame, directory, "10-testing-lab-reduction.png", () -> lab.showView(2));
        shot(frame, directory, "11-testing-lab-results.png", () -> lab.showView(0));
        shot(frame, directory, "12-testing-lab-matrix.png", () -> lab.showView(1));
        shot(frame, directory, "13-testing-lab-fault-check.png", () -> lab.showView(3));
        ResearchLabPage research = (ResearchLabPage) frame.page(ResearchLabPage.NAV);
        awaitWorker(() -> {
            frame.show(ResearchLabPage.NAV);
            return research.startStudy();
        });
        awaitWorker(research::startBounds);
        shot(frame, directory, "14-research-lab.png", () -> frame.show(ResearchLabPage.NAV));
        shot(frame, directory, "15-measured-dashboard.png", () -> {
            frame.show(TestingLabPage.NAV);
            lab.openMeasured();
        });
    }

    private static void awaitWorker(Supplier<SwingWorker<?, ?>> start) throws Exception {
        SwingWorker<?, ?>[] worker = new SwingWorker<?, ?>[1];
        SwingUtilities.invokeAndWait(() -> worker[0] = start.get());
        worker[0].get(10, TimeUnit.MINUTES);
        Thread.sleep(500);
        SwingUtilities.invokeAndWait(() -> { });
    }

    private static void shot(MainFrame frame, Path directory, String name, Runnable setup)
            throws InterruptedException, InvocationTargetException, IOException {
        SwingUtilities.invokeAndWait(setup);
        Thread.sleep(500);
        BufferedImage[] image = new BufferedImage[1];
        SwingUtilities.invokeAndWait(() -> {
            var root = frame.getRootPane();
            BufferedImage img = new BufferedImage(root.getWidth(), root.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            root.paint(g);
            g.dispose();
            image[0] = img;
        });
        ImageIO.write(image[0], "png", directory.resolve(name).toFile());
    }
}
