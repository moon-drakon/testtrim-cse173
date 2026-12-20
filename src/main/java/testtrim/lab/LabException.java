package testtrim.lab;

public final class LabException extends Exception {

    public enum Kind {
        TOOLS_MISSING("Lab tools missing"),
        COMPILE_ERROR("Compilation failed"),
        NO_TESTS_FOUND("No tests discovered"),
        MISSING_EXECUTION_DATA("JaCoCo execution data missing"),
        CLASS_MISMATCH("Class files changed or do not match"),
        INCONSISTENT_COVERAGE("Coverage data is inconsistent"),
        UNSUPPORTED_SIZE("Dataset too large for exact search"),
        TIMEOUT("Test run timed out"),
        PROCESS_ERROR("Test process failed"),
        CANCELLED("Cancelled");

        private final String title;

        Kind(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    private final Kind kind;

    public LabException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public LabException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
