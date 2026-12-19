package utils;

import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the maximum number of applications written in a pesticide
 * registration's "main agent usage count" field (for example "3回以内"
 * or "3回") so the yearly usage summary can flag definitions whose
 * recorded applications exceed the registered limit.
 *
 * <p>The field is free text imported from the registration master, so
 * the parse is deliberately conservative: the first integer directly
 * followed by 回 is taken as the limit, and texts without such a
 * number (for example "-" or a per-ingredient note) yield no limit
 * and are never flagged.
 */
public final class UsageLimit {

    private UsageLimit() {
    }

    private static final Pattern LIMIT_PATTERN = Pattern.compile("(\\d+)\\s*回");

    /**
     * Extract the application limit from a registration text.
     *
     * @param text the registered main agent usage count, may be null
     * @return the maximum number of applications, or empty when the
     * text carries no parseable limit
     */
    public static OptionalInt parse(String text) {
        if (text == null) {
            return OptionalInt.empty();
        }
        Matcher matcher = LIMIT_PATTERN.matcher(normalize(text));
        if (!matcher.find()) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(Integer.parseInt(matcher.group(1)));
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    /** Full-width digits become half-width and thousand separators are dropped. */
    static String normalize(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '０' && c <= '９') {
                sb.append((char) ('0' + (c - '０')));
            } else if (c == ',' || c == '，' || c == '、') {
                // drop thousand separators
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
