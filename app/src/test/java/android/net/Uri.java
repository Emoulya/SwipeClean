package android.net;

import java.io.File;
import java.io.Serializable;

/**
 * Lightweight Unit Test Stub for android.net.Uri.
 * Memungkinkan JVM unit test menjalankan fungsi tanpa dependency pada Android runtime atau Robolectric.
 */
public abstract class Uri implements Comparable<Uri>, Serializable {

    public static final Uri EMPTY = new StringUri("");

    public static Uri parse(String uriString) {
        if (uriString == null) return EMPTY;
        return new StringUri(uriString);
    }

    public static Uri fromFile(File file) {
        if (file == null) return EMPTY;
        return new StringUri("file://" + file.getAbsolutePath());
    }

    @Override
    public abstract String toString();

    @Override
    public int compareTo(Uri other) {
        if (other == null) return 1;
        return toString().compareTo(other.toString());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Uri)) return false;
        return toString().equals(o.toString());
    }

    @Override
    public int hashCode() {
        return toString().hashCode();
    }

    private static class StringUri extends Uri {
        private final String uriString;

        StringUri(String uriString) {
            this.uriString = uriString;
        }

        @Override
        public String toString() {
            return uriString;
        }
    }
}
