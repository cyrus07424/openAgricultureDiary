package utils;

/**
 * Helpers for building CSV output safely.
 */
public final class CsvUtils {

    private CsvUtils() {
    }

    /** Characters that can start a spreadsheet formula, including full-width variants. */
    private static final String FORMULA_MARKERS = "=+\uFF1D-\uFF0D@\uFF20\uFF0B";

    /**
     * Escape one CSV cell: neutralises spreadsheet formula injection and
     * quotes the value when it contains a comma, quote or line break
     * (RFC 4180). Formula markers are detected after any leading
     * whitespace or control characters, which spreadsheet applications
     * may skip before evaluating a cell.
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        int i = 0;
        while (i < v.length() && (v.charAt(i) <= ' ' || Character.isWhitespace(v.charAt(i)))) {
            i++;
        }
        if (i < v.length() && FORMULA_MARKERS.indexOf(v.charAt(i)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
