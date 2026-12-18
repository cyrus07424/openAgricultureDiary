package utils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses dilution factors as written in pesticide registrations
 * (for example "1000倍" or "1000～2000倍") and checks whether the
 * dilution factors a user entered stay within the registered range.
 *
 * <p>Both the registered dilution / usage amount and the user's own
 * dilution are stored as free text, so the check is deliberately
 * conservative: when either side carries no parseable dilution factor
 * (for example "原液" or a per-area usage amount), the value cannot be
 * judged and is treated as acceptable rather than rejected. Every
 * factor that can be parsed on the user side must be covered by one
 * of the registered intervals.
 */
public final class DilutionRange {

    private DilutionRange() {
    }

    private static final String NUMBER = "(\\d+(?:\\.\\d+)?)";
    private static final String SEPARATOR = "[\\uFF5E\\u301C~\\-\\uFF0D\\u2212]";

    /** "1000～2000倍" or "1000倍～2000倍" */
    private static final Pattern RANGE_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍?\\s*" + SEPARATOR + "\\s*" + NUMBER + "\\s*倍");
    /** "1000倍以上" */
    private static final Pattern AT_LEAST_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍\\s*以上");
    /** "1000倍を超える" / "1000倍超" */
    private static final Pattern OVER_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍\\s*(?:を超える|超)");
    /** "2000倍以下" */
    private static final Pattern AT_MOST_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍\\s*以下");
    /** "2000倍未満" */
    private static final Pattern UNDER_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍\\s*未満");
    /** "1000倍" */
    private static final Pattern SINGLE_PATTERN =
            Pattern.compile(NUMBER + "\\s*倍");
    /** A bare number or number range, with optional 倍 suffixes. */
    private static final Pattern BARE_INTERVAL_PATTERN =
            Pattern.compile("^" + NUMBER + "(?:\\s*倍)?(?:\\s*" + SEPARATOR + "\\s*"
                    + NUMBER + "(?:\\s*倍)?)?$");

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
     * Remove every match of the pattern from the text, collecting the
     * first capture group of each match into the sink as a double.
     * Returns the remaining text.
     */
    private static String extractBounds(String text, Pattern pattern, List<Double> sink) {
        Matcher matcher = pattern.matcher(text);
        StringBuffer rest = new StringBuffer();
        while (matcher.find()) {
            sink.add(Double.parseDouble(matcher.group(1)));
            matcher.appendReplacement(rest, " ");
        }
        matcher.appendTail(rest);
        return rest.toString();
    }

    /**
     * Extract every dilution interval mentioned in a text. A single
     * value such as "1000倍" becomes the degenerate interval
     * [1000, 1000]. Open bounds such as "1000倍以上" and "2000倍以下"
     * become half-open intervals; when a text carries exactly one
     * lower and one upper bound they are combined into the single
     * bounded interval they describe ("1000倍以上2000倍以下" means
     * [1000, 2000], not the union of the two half-open intervals).
     * Returns an empty list when the text mentions no dilution factor.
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

        List<Double> lowers = new ArrayList<>();
        List<Double> uppers = new ArrayList<>();
        remaining = extractBounds(remaining, AT_LEAST_PATTERN, lowers);
        List<Double> over = new ArrayList<>();
        remaining = extractBounds(remaining, OVER_PATTERN, over);
        for (double v : over) {
            lowers.add(Math.nextUp(v));
        }
        remaining = extractBounds(remaining, AT_MOST_PATTERN, uppers);
        List<Double> under = new ArrayList<>();
        remaining = extractBounds(remaining, UNDER_PATTERN, under);
        for (double v : under) {
            uppers.add(Math.nextDown(v));
        }
        if (lowers.size() == 1 && uppers.size() == 1) {
            ranges.add(new double[]{lowers.get(0), uppers.get(0)});
        } else {
            for (double lo : lowers) {
                ranges.add(new double[]{lo, Double.POSITIVE_INFINITY});
            }
            for (double hi : uppers) {
                ranges.add(new double[]{0, hi});
            }
        }

        Matcher singleMatcher = SINGLE_PATTERN.matcher(remaining);
        while (singleMatcher.find()) {
            double a = Double.parseDouble(singleMatcher.group(1));
            ranges.add(new double[]{a, a});
        }
        return ranges;
    }

    /**
     * Extract every dilution interval a user entered. Because the
     * value is entered in a dilution field, a bare number (or bare
     * range) without the 倍 suffix is also accepted as a dilution
     * factor. Empty when the text carries no parseable dilution
     * factor (for example "原液").
     */
    public static List<double[]> parseUserIntervals(String text) {
        List<double[]> ranges = parseRanges(text);
        if (!ranges.isEmpty()) {
            return ranges;
        }
        Matcher bare = BARE_INTERVAL_PATTERN.matcher(normalize(text).trim());
        if (bare.matches()) {
            double a = Double.parseDouble(bare.group(1));
            if (bare.group(2) != null) {
                double b = Double.parseDouble(bare.group(2));
                return List.of(new double[]{Math.min(a, b), Math.max(a, b)});
            }
            return List.of(new double[]{a, a});
        }
        return List.of();
    }

    /**
     * Whether every dilution factor the user entered stays within the
     * registered dilution range. Returns true when either side cannot
     * be parsed, because an unparseable value cannot be judged against
     * the registration. Each user interval must be fully covered by
     * one registered interval.
     */
    public static boolean isWithinRegisteredRange(String registeredDilution, String userDilution) {
        List<double[]> registered = parseRanges(registeredDilution);
        if (registered.isEmpty()) {
            return true;
        }
        List<double[]> userIntervals = parseUserIntervals(userDilution);
        if (userIntervals.isEmpty()) {
            return true;
        }
        for (double[] user : userIntervals) {
            boolean covered = false;
            for (double[] range : registered) {
                if (range[0] <= user[0] && user[1] <= range[1]) {
                    covered = true;
                    break;
                }
            }
            if (!covered) {
                return false;
            }
        }
        return true;
    }
}
