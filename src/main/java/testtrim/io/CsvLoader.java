package testtrim.io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import testtrim.model.CoverageModel;
import testtrim.model.DatasetException;

/**
 * Reads the TestTrim coverage format:
 * <pre>
 * # comment
 * requirements,R1,R2,R3
 * T1,R1,R3
 * T2,R2
 * </pre>
 * The first data line declares the universe. Every other line is one test followed by the
 * requirements it covers. Trailing empty cells are ignored so spreadsheet exports load cleanly.
 */
public final class CsvLoader {

    public static final String HEADER_KEYWORD = CoverageModel.CSV_HEADER;

    private CsvLoader() {
    }

    public static CoverageModel load(Path file) throws IOException, DatasetException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return parse(baseName(file.getFileName().toString()), reader);
        }
    }

    public static CoverageModel load(String name, InputStream in) throws IOException, DatasetException {
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return parse(name, reader);
        }
    }

    public static CoverageModel parse(String name, String text) throws DatasetException {
        try {
            return parse(name, new StringReader(text));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static CoverageModel parse(String name, Reader source) throws IOException, DatasetException {
        BufferedReader reader = new BufferedReader(source);
        List<String> requirements = null;
        Map<String, List<String>> tests = new LinkedHashMap<>();
        String line;
        int lineNumber = 0;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            if (lineNumber == 1 && !line.isEmpty() && line.charAt(0) == '\uFEFF') {
                line = line.substring(1);
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            List<String> cells = split(trimmed, lineNumber);
            if (requirements == null) {
                if (!cells.get(0).equalsIgnoreCase(HEADER_KEYWORD)) {
                    throw new DatasetException("Expected the header \"" + HEADER_KEYWORD
                            + ",<requirement IDs...>\" before any test rows.", lineNumber);
                }
                requirements = cells.subList(1, cells.size());
                validateHeader(requirements, lineNumber);
                continue;
            }
            String testId = cells.get(0);
            if (testId.equalsIgnoreCase(HEADER_KEYWORD)) {
                throw new DatasetException("The requirements header appears more than once; " + testId
                        + " is a reserved test ID.", lineNumber);
            }
            if (tests.containsKey(testId)) {
                throw new DatasetException("Duplicate test ID " + testId + ".", lineNumber);
            }
            if (tests.size() == CoverageModel.MAX_TESTS) {
                throw new DatasetException("At most " + CoverageModel.MAX_TESTS + " tests are supported.",
                        lineNumber);
            }
            tests.put(testId, cells.subList(1, cells.size()));
            try {
                validateRow(requirements, testId, tests.get(testId));
            } catch (DatasetException e) {
                throw new DatasetException(e.getMessage(), lineNumber);
            }
        }
        if (requirements == null) {
            throw new DatasetException("The file is empty: no \"" + HEADER_KEYWORD + "\" header was found.");
        }
        return CoverageModel.of(name, requirements, tests);
    }

    private static void validateHeader(List<String> requirements, int lineNumber) throws DatasetException {
        if (requirements.size() > CoverageModel.MAX_REQUIREMENTS) {
            throw new DatasetException("At most " + CoverageModel.MAX_REQUIREMENTS
                    + " requirements are supported, found " + requirements.size() + ".", lineNumber);
        }
        Set<String> seen = new HashSet<>();
        for (String requirement : requirements) {
            if (!CoverageModel.isValidId(requirement)) {
                throw new DatasetException("Invalid requirement ID \"" + requirement + "\".", lineNumber);
            }
            if (!seen.add(requirement)) {
                throw new DatasetException("Requirement " + requirement + " is declared more than once.",
                        lineNumber);
            }
        }
    }

    private static void validateRow(List<String> requirements, String testId, List<String> covered)
            throws DatasetException {
        CoverageModel.validateTestId(testId);
        Set<String> seen = new HashSet<>();
        for (String requirement : covered) {
            if (!requirements.contains(requirement)) {
                throw new DatasetException("Test " + testId + " covers unknown requirement " + requirement + ".");
            }
            if (!seen.add(requirement)) {
                throw new DatasetException("Test " + testId + " lists requirement " + requirement + " twice.");
            }
        }
    }

    private static List<String> split(String line, int lineNumber) throws DatasetException {
        if (line.indexOf('"') >= 0) {
            throw new DatasetException("Quoted fields are not supported; IDs cannot contain commas or quotes.",
                    lineNumber);
        }
        String[] raw = line.split(",", -1);
        int end = raw.length;
        while (end > 1 && raw[end - 1].trim().isEmpty()) {
            end--;
        }
        List<String> cells = new ArrayList<>(end);
        for (int k = 0; k < end; k++) {
            String cell = raw[k].trim();
            if (cell.isEmpty()) {
                throw new DatasetException("Empty cell in column " + (k + 1) + ".", lineNumber);
            }
            cells.add(cell);
        }
        return cells;
    }

    private static String baseName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }
}
