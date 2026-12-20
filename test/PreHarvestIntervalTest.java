import org.junit.Test;
import utils.PreHarvestInterval;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class PreHarvestIntervalTest {

    @Test
    public void dayBeforeHarvestMeansOneDay() {
        assertEquals(1, PreHarvestInterval.parseDays("収穫前日まで").getAsInt());
    }

    @Test
    public void daysBeforeHarvestAreParsed() {
        assertEquals(7, PreHarvestInterval.parseDays("収穫7日前まで").getAsInt());
    }

    @Test
    public void fullWidthDigitsAreParsed() {
        assertEquals(14, PreHarvestInterval.parseDays("収穫１４日前まで").getAsInt());
    }

    @Test
    public void rangeUsesTheLargestDays() {
        assertEquals(21, PreHarvestInterval.parseDays("収穫21日～7日前まで").getAsInt());
    }

    @Test
    public void textWithoutHarvestHasNoInterval() {
        assertFalse(PreHarvestInterval.parseDays("散布後7日間は入らない").isPresent());
        assertFalse(PreHarvestInterval.parseDays("-").isPresent());
        assertFalse(PreHarvestInterval.parseDays("").isPresent());
        assertFalse(PreHarvestInterval.parseDays(null).isPresent());
    }

    @Test
    public void dayCountsOfOtherConditionsAreIgnored() {
        assertEquals(7, PreHarvestInterval.parseDays("定植後30日以降、収穫7日前まで").getAsInt());
        assertFalse(PreHarvestInterval.parseDays("定植後30日以降").isPresent());
    }

    @Test
    public void commaSeparatedConditionsAreSplit() {
        assertEquals(7, PreHarvestInterval.parseDays("定植後30日以降，収穫7日前まで").getAsInt());
        assertEquals(7, PreHarvestInterval.parseDays("定植後30日以降,収穫7日前まで").getAsInt());
    }

    @Test
    public void nakaguroJoinedHarvestTermsKeepTheirModifier() {
        assertEquals(7, PreHarvestInterval.parseDays("収穫・出荷の7日前まで").getAsInt());
    }

    @Test
    public void harvestWithoutDaysOrDayBeforeHasNoInterval() {
        assertFalse(PreHarvestInterval.parseDays("収穫期まで").isPresent());
    }
}
