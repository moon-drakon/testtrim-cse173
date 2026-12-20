package testtrim.lab;

/** A JUnit test method, identified the same way the JUnit console launcher selects it. */
public record TestCaseId(String className, String method) implements Comparable<TestCaseId> {

    public String selector() {
        return className + "#" + method;
    }

    public String simpleName() {
        int dot = className.lastIndexOf('.');
        return className.substring(dot + 1) + "." + method;
    }

    @Override
    public int compareTo(TestCaseId other) {
        int byClass = className.compareTo(other.className);
        return byClass != 0 ? byClass : method.compareTo(other.method);
    }
}
