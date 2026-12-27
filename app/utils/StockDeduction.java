package utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Computes the stock quantity left after one pesticide application
 * (issue #10, stock auto-deduction increment).
 *
 * <p>The deduction reuses the dilution estimate of
 * {@link DilutionCalculator}: the amount used is the estimated
 * undiluted volume for the definition's dilution and spray volume.
 * It is deliberately conservative and returns no result when the
 * estimate cannot be made, when no stock is recorded, or when the
 * recorded stock unit is not a volume unit that the estimate (in
 * millilitres) can be converted into (ml, cc, L or their Japanese
 * spellings). Weight or count units are never guessed. The result
 * never goes below zero and is rounded to three decimals, matching
 * the stock_quantity column scale.
 */
public final class StockDeduction {

    private StockDeduction() {
    }

    public static Optional<BigDecimal> quantityAfterUse(BigDecimal stockQuantity, String stockUnit,
                                                        String dilution, String sprayVolume) {
        if (stockQuantity == null) {
            return Optional.empty();
        }
        OptionalDouble divisor = millilitresPerStockUnit(stockUnit);
        if (divisor.isEmpty()) {
            return Optional.empty();
        }
        OptionalDouble usedMl = DilutionCalculator.estimateMl(dilution, sprayVolume);
        if (usedMl.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal used = BigDecimal.valueOf(usedMl.getAsDouble())
                .divide(BigDecimal.valueOf(divisor.getAsDouble()), 6, RoundingMode.HALF_UP);
        BigDecimal remaining = stockQuantity.subtract(used);
        if (remaining.signum() < 0) {
            remaining = BigDecimal.ZERO;
        }
        return Optional.of(remaining.setScale(3, RoundingMode.HALF_UP).stripTrailingZeros());
    }

    /**
     * Computes the stock quantity after returning one application, the
     * inverse of {@link #quantityAfterUse}: used when a work history
     * entry that deducted stock is deleted, or before re-deducting
     * when such an entry is edited. The same conservative rules apply
     * (volume units only, estimable definitions only). Because the
     * original deduction is clamped at zero, restoring after a
     * clamped deduction can add back up to the full estimate; the
     * stock figures are estimates throughout, so this stays an
     * estimate-based adjustment rather than an exact ledger.
     */
    public static Optional<BigDecimal> quantityAfterRestore(BigDecimal stockQuantity, String stockUnit,
                                                            String dilution, String sprayVolume) {
        if (stockQuantity == null) {
            return Optional.empty();
        }
        OptionalDouble divisor = millilitresPerStockUnit(stockUnit);
        if (divisor.isEmpty()) {
            return Optional.empty();
        }
        OptionalDouble usedMl = DilutionCalculator.estimateMl(dilution, sprayVolume);
        if (usedMl.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal restored = BigDecimal.valueOf(usedMl.getAsDouble())
                .divide(BigDecimal.valueOf(divisor.getAsDouble()), 6, RoundingMode.HALF_UP);
        return Optional.of(stockQuantity.add(restored)
                .setScale(3, RoundingMode.HALF_UP).stripTrailingZeros());
    }

    private static OptionalDouble millilitresPerStockUnit(String stockUnit) {
        if (stockUnit == null) {
            return OptionalDouble.empty();
        }
        String unit = DilutionRange.normalize(stockUnit).trim()
                .replace('\uFF4C', 'l') // full-width l
                .replace('\uFF2C', 'L') // full-width L
                .replace('\uFF4D', 'm'); // full-width m
        switch (unit) {
            case "ml":
            case "mL":
            case "ML":
            case "cc":
            case "ミリリットル":
                return OptionalDouble.of(1.0);
            case "L":
            case "l":
            case "リットル":
                return OptionalDouble.of(1000.0);
            default:
                return OptionalDouble.empty();
        }
    }
}
