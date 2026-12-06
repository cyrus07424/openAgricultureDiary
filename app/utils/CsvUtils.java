package utils;

/**
 * Helpers for building CSV output safely.
 */
public final class CsvUtils {

    private CsvUtils() {
    }

    /**
     * Escape one CSV cell: neutralises spreadsheet formula injection
     * (cells starting with =, +, - or @) and quotes the value when it
     * contains a comma, quote or line break (RFC 4180).
     */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty() && (v.charAt(0) == '=' || v.charAt(0) == '+' || v.charAt(0) == '-' || v.charAt(0) == '@')) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }
}
