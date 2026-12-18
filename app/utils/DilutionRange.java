package utils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses dilution factors as written in pesticide registrations
 * (for example "1000倍" or "1000～2000倍") and checks whether a
 * user-entered dilution stays within the registered range.
 *
 * <p>Both the registered dilution / usage amount and the user's own
 * dilution are stored as free text, so the check is deliberately
 * conservative: when either side carries no parseable dilution factor
 * (for example "原液" or a per-area usage amount), the value cannot be
 * judged and is treated as acceptable rather than rejected.
 */
public final class DilutionRange {

    private DilutionRange() {
    }

    private static final String NUMBER = "(\\d+(?:\\.\\d+)?)";
    private static final String SEPARATOR = "[\\uFF5E\\u301C~\\-\\uFF0D\\u2212]";

    /** "1000～2000倍" */
    private static final Pattern RANGE_PATTERN =
            Pattern.compile(NUMBER + "\\s*" + SEPARATOR + "\\s*" + NUMBER + "\\s*倍");
    /** "1000倍以上" */
    private static final Pattern AT_LEAST_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍\\s*以上");
    /** "1000倍以下" */
    private static final Pattern AT_MOST_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍\\s*以下");
    /** "1000倍" */
    private static final Pattern SINGLE_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍");

    /**
     * Normalise a dilution text for parsing: full-width digits and
     * punctuation become half-width and thousand separators are dropped.
     */
    static String normalize(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\uFF10' && c <= '\uFF19') {
                sb.append((char) ('0' + (c - '\uFF10')));
            } else if (c == '\uFF0E') {
                sb.append('.');
            } else if (c == ',' || c == '\uFF0C') {
                // thousand separator: drop
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Extract every dilution interval mentioned in a text. A single
     * value such as "1000倍" becomes the degenerate interval
     * [1000, 1000]; "1000倍以上" becomes [1000, +inf) and "2000倍以下"
     * becomes [0, 2000]. Returns an empty list when the text mentions
     * no dilution factor.
     */
    public static List<double[]> parseRanges(String text) {
        String remaining = normalize(text);
        List<double[]> ranges = new ArrayList<>();

        Matcher rangeMatcher = RANGE_PATTERN.matcher(remaining);
        StringBuffer rest = new StringBuffer();
        while (rangeMatcher.find()) {
            double a = Double.parseDouble(rangeMatcher.group(1));
            double b = Double.parseDouble(rangeMatcher.group(2));
            ranges.add(new double[]{Math.min(a, b), Math.max(a, b)});
            rangeMatcher.appendReplacement(rest, " ");
        }
        rangeMatcher.appendTail(rest);
        remaining = rest.toString();

        Matcher atLeastMatcher = AT_LEAST_PATTERN.matcher(remaining);
        rest = new StringBuffer();
        while (atLeastMatcher.find()) {
            double a = Double.parseDouble(atLeastMatcher.group(1));
            ranges.add(new double[]{a, Double.POSITIVE_INFINITY});
            atLeastMatcher.appendReplacement(rest, " ");
        }
        atLeastMatcher.appendTail(rest);
        remaining = rest.toString();

        Matcher atMostMatcher = AT_MOST_PATTERN.matcher(remaining);
        rest = new StringBuffer();
        while (atMostMatcher.find()) {
            double a = Double.parseDouble(atMostMatcher.group(1));
            ranges.add(new double[]{0, a});
            atMostMatcher.appendReplacement(rest, " ");
        }
        atMostMatcher.appendTail(rest);
        remaining = rest.toString();

        Matcher singleMatcher = SINGLE_PATTERN.matcher(remaining);
        while (singleMatcher.find()) {
            double a = Double.parseDouble(singleMatcher.group(1));
            ranges.add(new double[]{a, a});
        }
        return ranges;
    }

    /** A bare number or number range, optionally followed by 倍. */
    private static final Pattern BARE_INTERVAL_PATTERN =
            Pattern.compile("^" + NUMBER + "(?:\\s*" + SEPARATOR + "\\s*" + NUMBER + ")?\\s*倍?$");

    /**
     * Extract the dilution interval a user entered: the first range or
     * single value found in the text. Because the value is entered in
     * a dilution field, a bare number (or bare range) without the 倍
     * suffix is also accepted as a dilution factor. Empty when the
     * text carries no parseable dilution factor (for example "原液").
     */
    public static Optional<double[]> parseInterval(String text) {
        List<double[]> ranges = parseRanges(text);
        if (!ranges.isEmpty()) {
            return Optional.of(ranges.get(0));
        }
        Matcher bare = BARE_INTERVAL_PATTERN.matcher(normalize(text).trim());
        if (bare.matches()) {
            double a = Double.parseDouble(bare.group(1));
            if (bare.group(2) != null) {
                double b = Double.parseDouble(bare.group(2));
                return Optional.of(new double[]{Math.min(a, b), Math.max(a, b)});
            }
            return Optional.of(new double[]{a, a});
        }
        return Optional.empty();
    }

    /**
     * Whether the user's dilution stays within the registered dilution
     * range. Returns true when either side cannot be parsed, because
     * an unparseable value cannot be judged against the registration.
     * A user-entered range must be fully covered by one registered
     * interval; a single value must fall inside one of them.
     */
    public static boolean isWithinRegisteredRange(String registeredDilution, String userDilution) {
        List<double[]> registered = parseRanges(registeredDilution);
        if (registered.isEmpty()) {
            return true;
        }
        Optional<double[]> user = parseInterval(userDilution);
        if (user.isEmpty()) {
            return true;
        }
        double lo = user.get()[0];
        double hi = user.get()[1];
        for (double[] range : registered) {
            if (range[0] <= lo && hi <= range[1]) {
                return true;
            }
        }
        return false;
    }
}
