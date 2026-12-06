import org.junit.Test;
import utils.CsvUtils;

import static org.junit.Assert.assertEquals;

public class CsvUtilsTest {

    @Test
    public void plainValueIsUnchanged() {
        assertEquals("hello", CsvUtils.escape("hello"));
    }

    @Test
    public void nullBecomesEmpty() {
        assertEquals("", CsvUtils.escape(null));
    }

    @Test
    public void commaAndQuoteAreQuoted() {
        assertEquals("\"a,\"\"b\"\"\"", CsvUtils.escape("a,\"b\""));
    }

    @Test
    public void formulaAfterLeadingWhitespaceIsNeutralised() {
        assertEquals("' =SUM(A1:A2)", CsvUtils.escape(" =SUM(A1:A2)"));
        assertEquals("'\t=1+1", CsvUtils.escape("\t=1+1"));
    }

    @Test
    public void fullWidthFormulaMarkerIsNeutralised() {
        assertEquals("'\uFF1D1+2", CsvUtils.escape("\uFF1D1+2"));
    }

    @Test
    public void formulaInjectionIsNeutralised() {
        assertEquals("'=SUM(A1:A2)", CsvUtils.escape("=SUM(A1:A2)"));
        assertEquals("'+cmd", CsvUtils.escape("+cmd"));
        assertEquals("'-1+1", CsvUtils.escape("-1+1"));
        assertEquals("'@mention", CsvUtils.escape("@mention"));
    }
}
