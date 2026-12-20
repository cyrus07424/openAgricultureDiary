package utils;

import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the pre-harvest interval written in a pesticide registration's
 * "usage time" field (for example "収穫前日まで", "収穫7日前まで" or
 * "収穫21日～7日前まで") so the yearly usage summary can show, for each
 * definition, the earliest harvest date implied by its last recorded
 * application.
 *
 * <p>The field is free text imported from the registration master, so
 * the parse is deliberately conservative: it only applies to texts that
 * mention 収穫 (harvest). "収穫前日" without a number means 1 day. When a
 * range is written, the largest number of days is used, because that
 * yields the latest (safest) earliest-harvest date. Texts without a
 * harvest mention, or without any day count, yield no interval and are
 * never used to derive a date.
 */
public final class PreHarvestInterval {

    private PreHarvestInterval() {
    }

    private static final Pattern DAYS_PATTERN = Pattern.compile("(\\d+)\\s*日");

    /**
     * Extract the pre-harvest interval in days from a registration text.
     *
     * @param text the registered usage time, may be null
     * @return the interval in days, or empty when the text carries no
     * parseable harvest interval
     */
    public static OptionalInt parseDays(String text) {
        if (text == null) {
            return OptionalInt.empty();
        }
        String normalized = UsageLimit.normalize(text);
        if (!normalized.contains("収穫")) {
            return OptionalInt.empty();
        }
        int max = -1;
        Matcher matcher = DAYS_PATTERN.matcher(normalized);
        while (matcher.find()) {
            try {
                max = Math.max(max, Integer.parseInt(matcher.group(1)));
            } catch (NumberFormatException e) {
                // ignore unparseable numbers and keep scanning
            }
        }
        if (max >= 0) {
            return OptionalInt.of(max);
        }
        if (normalized.contains("前日")) {
            return OptionalInt.of(1);
        }
        return OptionalInt.empty();
    }
}
