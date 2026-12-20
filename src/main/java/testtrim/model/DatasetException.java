package testtrim.model;

public class DatasetException extends Exception {

    private final int lineNumber;

    public DatasetException(String message) {
        this(message, 0);
    }

    public DatasetException(String message, int lineNumber) {
        super(lineNumber > 0 ? "Line " + lineNumber + ": " + message : message);
        this.lineNumber = lineNumber;
    }

    public int lineNumber() {
        return lineNumber;
    }
}
