import org.junit.Test;
import utils.StockDeduction;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class StockDeductionTest {

    private static Optional<BigDecimal> after(String qty, String unit, String dilution, String volume) {
        return StockDeduction.quantityAfterUse(
                qty == null ? null : new BigDecimal(qty), unit, dilution, volume);
    }

    @Test
    public void deductsEstimateInLitres() {
        // 100 L at 1000x uses 100 ml = 0.1 L
        Optional<BigDecimal> result = after("1.5", "L", "1000倍", "100L");
        assertTrue(result.isPresent());
        assertEquals(0, new BigDecimal("1.4").compareTo(result.get()));
    }

    @Test
    public void deductsEstimateInMillilitres() {
        // 10 L at 500x uses 20 ml
        Optional<BigDecimal> result = after("500", "ml", "500倍", "10L");
        assertTrue(result.isPresent());
        assertEquals(0, new BigDecimal("480").compareTo(result.get()));
    }

    @Test
    public void fullWidthUnitIsAccepted() {
        Optional<BigDecimal> result = after("500", "ｍｌ", "500倍", "10L");
        assertTrue(result.isPresent());
        assertEquals(0, new BigDecimal("480").compareTo(result.get()));
    }

    @Test
    public void neverGoesBelowZero() {
        Optional<BigDecimal> result = after("10", "ml", "500倍", "10L");
        assertTrue(result.isPresent());
        assertEquals(0, BigDecimal.ZERO.compareTo(result.get()));
    }

    @Test
    public void noStockRecordedGivesNoDeduction() {
        assertTrue(after(null, "L", "1000倍", "100L").isEmpty());
    }

    @Test
    public void nonVolumeUnitGivesNoDeduction() {
        assertTrue(after("3", "本", "1000倍", "100L").isEmpty());
        assertTrue(after("3", null, "1000倍", "100L").isEmpty());
        assertTrue(after("3", "kg", "1000倍", "100L").isEmpty());
    }

    @Test
    public void unestimableDefinitionGivesNoDeduction() {
        // Range dilution and missing spray volume cannot be estimated.
        assertTrue(after("1.5", "L", "1000～2000倍", "100L").isEmpty());
        assertTrue(after("1.5", "L", "1000倍", null).isEmpty());
        assertTrue(after("1.5", "L", "原液", "100L").isEmpty());
    }
}
