import org.junit.Test;
import utils.UsageLimit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class UsageLimitTest {

    @Test
    public void limitWithWithinSuffixIsParsed() {
        assertEquals(3, UsageLimit.parse("3回以内").getAsInt());
    }

    @Test
    public void plainLimitIsParsed() {
        assertEquals(2, UsageLimit.parse("2回").getAsInt());
    }

    @Test
    public void fullWidthDigitsAreParsed() {
        assertEquals(4, UsageLimit.parse("４回以内").getAsInt());
    }

    @Test
    public void firstCountInTextWins() {
        assertEquals(3, UsageLimit.parse("3回以内 (有効成分の総使用回数は5回)").getAsInt());
    }

    @Test
    public void textWithoutCountHasNoLimit() {
        assertFalse(UsageLimit.parse("-").isPresent());
        assertFalse(UsageLimit.parse("").isPresent());
        assertFalse(UsageLimit.parse(null).isPresent());
        assertFalse(UsageLimit.parse("回数制限なし").isPresent());
    }

    @Test
    public void rowFlagsCountsOverTheLimit() {
        models.PesticideUsageSummaryRow over =
                new models.PesticideUsageSummaryRow("label", 4, "3回以内", 3);
        models.PesticideUsageSummaryRow atLimit =
                new models.PesticideUsageSummaryRow("label", 3, "3回以内", 3);
        models.PesticideUsageSummaryRow unknown =
                new models.PesticideUsageSummaryRow("label", 10, "-", null);
        assertTrue(over.isExceeded());
        assertFalse(atLimit.isExceeded());
        assertFalse(unknown.isExceeded());
    }
}
