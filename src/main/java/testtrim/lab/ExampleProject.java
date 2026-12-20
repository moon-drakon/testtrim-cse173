package testtrim.lab;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A Java project bundled under {@code examples/}: a base folder plus an optional overlay that replaces some files. */
public record ExampleProject(String id, String title, String description, String base, String overlay) {

    public static final ExampleProject CHECKOUT = new ExampleProject("checkout", "Checkout service",
            "Cart, discounts, delivery and payable amount. 17 JUnit tests, one disabled.", "checkout", null);

    public static final ExampleProject CHECKOUT_DEFECT = new ExampleProject("checkout-defect",
            "Checkout service with an injected defect",
            "Free delivery uses > instead of >= at the 2,000 Tk threshold. One test must fail.",
            "checkout", "checkout-defect");

    public static final List<ExampleProject> ALL = List.of(CHECKOUT, CHECKOUT_DEFECT);

    public static ExampleProject byId(String id) {
        for (ExampleProject project : ALL) {
            if (project.id.equals(id)) {
                return project;
            }
        }
        return null;
    }

    boolean isIntentionallyDisabled(TestCaseId test, String reason) {
        return "checkout".equals(base)
                && test.equals(new TestCaseId("shop.CheckoutTest", "giftCardReducesPayable"))
                && reason.equals("Gift card payment is not implemented yet");
    }

    /** Copies the sources into {@code target} and returns the relative paths written. */
    public List<String> extractTo(Path target) throws IOException {
        List<String> written = new ArrayList<>();
        copyFolder(base, target, written);
        if (overlay != null) {
            copyFolder(overlay, target, written);
        }
        return written;
    }

    private static void copyFolder(String folder, Path target, List<String> written) throws IOException {
        for (String relative : index(folder)) {
            Path file = target.resolve(relative).normalize();
            if (!file.startsWith(target)) {
                throw new IOException("Invalid path in example index: " + relative);
            }
            Files.createDirectories(file.getParent());
            try (InputStream in = open("/examples/" + folder + "/" + relative)) {
                Files.write(file, in.readAllBytes());
            }
            if (!written.contains(relative)) {
                written.add(relative);
            }
        }
    }

    private static List<String> index(String folder) throws IOException {
        List<String> files = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                open("/examples/" + folder + "/files.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    files.add(line.strip());
                }
            }
        }
        return files;
    }

    private static InputStream open(String resource) throws IOException {
        InputStream in = ExampleProject.class.getResourceAsStream(resource);
        if (in == null) {
            throw new IOException("Bundled resource not found: " + resource);
        }
        return in;
    }
}
