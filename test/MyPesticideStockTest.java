import models.MyPesticide;
import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.assertEquals;

public class MyPesticideStockTest {

    @Test
    public void noStockRecordedGivesEmptyText() {
        MyPesticide m = new MyPesticide();
        assertEquals("", m.getStockText());
    }

    @Test
    public void quantityAndUnitAreCombined() {
        MyPesticide m = new MyPesticide();
        m.setStockQuantity(new BigDecimal("1.500"));
        m.setStockUnit("L");
        assertEquals("1.5 L", m.getStockText());
    }

    @Test
    public void quantityWithoutUnitIsShownAlone() {
        MyPesticide m = new MyPesticide();
        m.setStockQuantity(new BigDecimal("3"));
        assertEquals("3", m.getStockText());
    }

    @Test
    public void blankUnitIsIgnored() {
        MyPesticide m = new MyPesticide();
        m.setStockQuantity(new BigDecimal("500"));
        m.setStockUnit("  ");
        assertEquals("500", m.getStockText());
    }
}
