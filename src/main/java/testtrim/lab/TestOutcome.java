package testtrim.lab;

public record TestOutcome(TestCaseId id, Status status, String message, double seconds) {

    /** The legacy JUnit XML format reports unexpected skips and aborts together. */
    public enum Status { PASSED, FAILED, ERROR, DISABLED, SKIPPED }

    public boolean blocksBaseline() {
        return status != Status.PASSED && status != Status.DISABLED;
    }

    public boolean failed() {
        return status == Status.FAILED || status == Status.ERROR;
    }
}
