package testtrim.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.Path;
import testtrim.model.CoverageModel;

public final class CsvWriter {

    private CsvWriter() {
    }

    public static String format(CoverageModel model) {
        StringBuilder out = new StringBuilder();
        out.append(CsvLoader.HEADER_KEYWORD);
        for (String requirement : model.requirementIds()) {
            out.append(',').append(requirement);
        }
        out.append('\n');
        for (int i = 0; i < model.testCount(); i++) {
            out.append(model.testId(i));
            for (String requirement : model.coverageOf(i)) {
                out.append(',').append(requirement);
            }
            out.append('\n');
        }
        return out.toString();
    }

    public static void write(CoverageModel model, Path file) throws IOException {
        Path destination = file.toAbsolutePath();
        Path temporary = Files.createTempFile(destination.getParent(), ".testtrim-", ".tmp");
        try {
            Files.writeString(temporary, format(model), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
