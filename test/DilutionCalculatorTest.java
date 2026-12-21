import org.junit.Test;
import utils.DilutionCalculator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DilutionCalculatorTest {

    @Test
    public void litresAtThousandFoldGiveMillilitres() {
        assertEquals(100.0, DilutionCalculator.estimateMl("1000倍", "100L").getAsDouble(), 0.001);
        assertEquals("100 ml", DilutionCalculator.estimateText("1000倍", "100L"));
    }

    @Test
    public void litresWrittenInJapaneseAreParsed() {
        assertEquals(400.0, DilutionCalculator.estimateMl("500倍", "200リットル").getAsDouble(), 0.001);
        assertEquals("400 ml", DilutionCalculator.estimateText("500倍", "200リットル"));
    }

    @Test
    public void resultOfOneLitreOrMoreIsShownInLitres() {
        assertEquals(2000.0, DilutionCalculator.estimateMl("100倍", "200L").getAsDouble(), 0.001);
        assertEquals("2 L", DilutionCalculator.estimateText("100倍", "200L"));
        assertEquals("1.5 L", DilutionCalculator.estimateText("1000倍", "1500L"));
    }

    @Test
    public void millilitreVolumesAreParsed() {
        assertEquals(1.0, DilutionCalculator.estimateMl("1000倍", "1000ml").getAsDouble(), 0.001);
        assertEquals("1 ml", DilutionCalculator.estimateText("1000倍", "1000ml"));
    }

    @Test
    public void fullWidthDigitsAndUnitsAreParsed() {
        assertEquals("100 ml", DilutionCalculator.estimateText("１，０００倍", "１００Ｌ"));
    }

    @Test
    public void rangeDilutionYieldsNoEstimate() {
        assertTrue(DilutionCalculator.estimateMl("1000～2000倍", "100L").isEmpty());
        assertEquals("", DilutionCalculator.estimateText("1000～2000倍", "100L"));
    }

    @Test
    public void undilutedOrUnparseableDilutionYieldsNoEstimate() {
        assertTrue(DilutionCalculator.estimateMl("原液", "100L").isEmpty());
        assertTrue(DilutionCalculator.estimateMl(null, "100L").isEmpty());
        assertEquals("", DilutionCalculator.estimateText("", "100L"));
    }

    @Test
    public void volumeWithoutUnitYieldsNoEstimate() {
        assertTrue(DilutionCalculator.estimateMl("1000倍", "100").isEmpty());
        assertTrue(DilutionCalculator.estimateMl("1000倍", "適量").isEmpty());
        assertTrue(DilutionCalculator.estimateMl("1000倍", null).isEmpty());
    }

    @Test
    public void multipleVolumesYieldNoEstimate() {
        assertTrue(DilutionCalculator.estimateMl("1000倍", "100Lと50L").isEmpty());
    }
}
