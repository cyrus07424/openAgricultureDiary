package utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.OptionalDouble;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Estimates how much undiluted pesticide is needed for a spray volume
 * at a given dilution factor (issue #10, dilution calculation increment).
 *
 * <p>Both the dilution and the spray volume of a user's own pesticide
 * definition are stored as free text, so the estimate is deliberately
 * conservative: it is only produced when the dilution is a single
 * factor (for example "1000倍") and the spray volume carries exactly
 * one amount with a volume unit (L, l, リットル, ml, mL or cc). A range
 * dilution, an undiluted use ("原液") or a per-area amount without a
 * total volume cannot be judged and yields no estimate.
 */
public final class DilutionCalculator {

    private DilutionCalculator() {
    }

    private static final Pattern VOLUME_PATTERN = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(リットル|ml|mL|ML|cc|L|l)(?![a-zA-Z])");

    /**
     * The single dilution factor mentioned in a text, if there is
     * exactly one and it is a single value rather than a range or an
     * open bound.
     */
    public static OptionalDouble dilutionFactor(String text) {
        if (text == null) {
            return OptionalDouble.empty();
        }
        List<double[]> ranges = DilutionRange.parseRanges(text);
        if (ranges.size() != 1) {
            return OptionalDouble.empty();
        }
        double[] range = ranges.get(0);
        if (range[0] != range[1] || range[0] <= 0
                || Double.isInfinite(range[0]) || Double.isInfinite(range[1])) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(range[0]);
    }

    /**
     * The spray volume mentioned in a text, in millilitres, when the
     * text carries exactly one amount with a volume unit.
     */
    public static OptionalDouble sprayVolumeMl(String text) {
        if (text == null) {
            return OptionalDouble.empty();
        }
        String normalized = DilutionRange.normalize(text)
                .replace('\uFF4C', 'l') // full-width l
                .replace('\uFF2C', 'L') // full-width L
                .replace('\uFF4D', 'm'); // full-width m
        Matcher matcher = VOLUME_PATTERN.matcher(normalized);
        double ml = 0;
        int found = 0;
        while (matcher.find()) {
            double amount = Double.parseDouble(matcher.group(1));
            String unit = matcher.group(2);
            if (unit.equals("L") || unit.equals("l") || unit.equals("リットル")) {
                ml = amount * 1000.0;
            } else {
                ml = amount;
            }
            found++;
        }
        if (found != 1 || ml <= 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(ml);
    }

    /**
     * Estimated amount of undiluted pesticide, in millilitres:
     * spray volume divided by the dilution factor.
     */
    public static OptionalDouble estimateMl(String dilution, String sprayVolume) {
        OptionalDouble factor = dilutionFactor(dilution);
        OptionalDouble volumeMl = sprayVolumeMl(sprayVolume);
        if (factor.isEmpty() || volumeMl.isEmpty()) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(volumeMl.getAsDouble() / factor.getAsDouble());
    }

    /**
     * Human readable estimate such as "100 ml" or "1.5 L", or an empty
     * string when no estimate can be made.
     */
    public static String estimateText(String dilution, String sprayVolume) {
        OptionalDouble estimate = estimateMl(dilution, sprayVolume);
        if (estimate.isEmpty()) {
            return "";
        }
        double ml = estimate.getAsDouble();
        if (ml >= 1000.0) {
            return format(ml / 1000.0) + " L";
        }
        return format(ml) + " ml";
    }

    private static String format(double value) {
        return BigDecimal.valueOf(value)
                .setScale(2, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
    }
}
