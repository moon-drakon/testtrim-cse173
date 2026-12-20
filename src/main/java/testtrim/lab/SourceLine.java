package testtrim.lab;

/** One executable source line, for example {@code shop/Cart.java} line 23. */
public record SourceLine(String file, int line) implements Comparable<SourceLine> {

    public String label() {
        int slash = file.lastIndexOf('/');
        return file.substring(slash + 1) + ":" + line;
    }

    public String key() {
        return file + ":" + line;
    }

    @Override
    public int compareTo(SourceLine other) {
        int byFile = file.compareTo(other.file);
        return byFile != 0 ? byFile : Integer.compare(line, other.line);
    }

    @Override
    public String toString() {
        return key();
    }
}
