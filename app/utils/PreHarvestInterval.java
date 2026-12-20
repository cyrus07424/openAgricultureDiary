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
 * <p>The field is free text imported from the registration master and can
 * combine several timing conditions (for example
 * "定植後30日以降、収穫7日前まで"). The parse is deliberately
 * conservative: the text is split into segments on 、 and similar
 * delimiters, and only segments that mention 収穫 (harvest) are
 * considered, so a day count belonging to another condition never leaks
 * into the harvest interval. "収穫前日" without a number means 1 day.
 * When a harvest segment writes a range, the largest number of days in
 * that segment is used, because that yields the latest (safest)
 * earliest-harvest date. Texts without a harvest segment, or without any
 * day count in one, yield no interval and are never used to derive a
 * date.
 */
public final class PreHarvestInterval {

    private PreHarvestInterval() {
    }

    /** Full-width digits become half-width; delimiters are kept for segmentation. */
    static String normalizeDigits(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '０' && c <= '９') {
                sb.append((char) ('0' + (c - '０')));
            } else if (c == '，') {
                sb.append(',');
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static final Pattern DAYS_PATTERN = Pattern.compile("(\\d+)\\s*日");
    private static final Pattern SEGMENT_SPLIT = Pattern.compile("[、。，;；・\\n]");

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
        String normalized = normalizeDigits(text);
        if (!normalized.contains("収穫")) {
            return OptionalInt.empty();
        }
        int max = -1;
        boolean dayBefore = false;
        for (String segment : SEGMENT_SPLIT.split(normalized)) {
            if (!segment.contains("収穫")) {
                continue;
            }
            Matcher matcher = DAYS_PATTERN.matcher(segment);
            while (matcher.find()) {
                try {
                    max = Math.max(max, Integer.parseInt(matcher.group(1)));
                } catch (NumberFormatException e) {
                    // ignore unparseable numbers and keep scanning
                }
            }
            if (segment.contains("前日")) {
                dayBefore = true;
            }
        }
        if (max >= 0) {
            return OptionalInt.of(max);
        }
        if (dayBefore) {
            return OptionalInt.of(1);
        }
        return OptionalInt.empty();
    }
}
