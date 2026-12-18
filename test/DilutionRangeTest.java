import org.junit.Test;
import utils.DilutionRange;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class DilutionRangeTest {

    @Test
    public void singleRegisteredValueAcceptsSameValue() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000倍", "1000倍"));
    }

    @Test
    public void singleRegisteredValueRejectsOtherValue() {
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍", "500倍"));
    }

    @Test
    public void rangeAcceptsValueInside() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1500倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1000倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "2000倍"));
    }

    @Test
    public void rangeRejectsValueOutside() {
        assertFalse(DilutionRange.isWithinRegisteredRange("1000～2000倍", "500倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000～2000倍", "3000倍"));
    }

    @Test
    public void userRangeMustBeCoveredByRegisteredRange() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1200～1800倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1200～2500倍"));
    }

    @Test
    public void plainNumberWithoutUnitIsParsed() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1500"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000～2000倍", "2500"));
    }

    @Test
    public void fullWidthDigitsAndThousandSeparatorsAreParsed() {
        assertTrue(DilutionRange.isWithinRegisteredRange("１，０００～２，０００倍", "1,500倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("１，０００～２，０００倍", "５００倍"));
    }

    @Test
    public void multipleRegisteredValuesFormAUnion() {
        assertTrue(DilutionRange.isWithinRegisteredRange("500倍・1000倍", "500倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange("500倍・1000倍", "1000倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("500倍・1000倍", "750倍"));
    }

    @Test
    public void atLeastAndAtMostAreHonoured() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000倍以上", "2000倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍以上", "500倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange("2000倍以下", "1000倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("2000倍以下", "3000倍"));
    }

    @Test
    public void unparseableRegisteredTextCannotJudge() {
        assertTrue(DilutionRange.isWithinRegisteredRange("原液", "500倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange("", "500倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange(null, "500倍"));
    }

    @Test
    public void unparseableUserTextCannotJudge() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "原液"));
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", ""));
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", null));
    }

    @Test
    public void rangeWithUnitOnBothEndpointsIsOneRange() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000倍～2000倍", "1500倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍～2000倍", "500倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1000倍～2000倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1000倍～3000倍"));
    }

    @Test
    public void everyUserFactorMustBeWithinRange() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1500倍・1800倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000～2000倍", "1500倍・500倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000～2000倍", "500倍・1200～1500倍"));
    }

    @Test
    public void pairedBoundsFormOneBoundedInterval() {
        assertTrue(DilutionRange.isWithinRegisteredRange("1000倍以上2000倍以下", "1500倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍以上2000倍以下", "500倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍以上2000倍以下", "3000倍"));
    }

    @Test
    public void exclusiveQualifiersAreNotExactValues() {
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍", "1000倍未満"));
        assertTrue(DilutionRange.isWithinRegisteredRange("1000倍未満", "500倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍未満", "1000倍"));
        assertTrue(DilutionRange.isWithinRegisteredRange("1000倍を超える", "2000倍"));
        assertFalse(DilutionRange.isWithinRegisteredRange("1000倍を超える", "1000倍"));
    }

    @Test
    public void parseRangesExtractsIntervals() {
        assertEquals(1, DilutionRange.parseRanges("1000～2000倍").size());
        assertEquals(2, DilutionRange.parseRanges("500倍・1000倍").size());
        assertEquals(0, DilutionRange.parseRanges("10a当たり2L").size());
    }
}
