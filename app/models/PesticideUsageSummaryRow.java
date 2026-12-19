package models;

/**
 * One row of the by-pesticide table in the yearly pesticide usage
 * summary: the definition's display label, how many applications were
 * recorded in the year, and the registered application limit of the
 * underlying registration (when one could be parsed).
 */
public class PesticideUsageSummaryRow {

    private final String label;
    private final long count;
    private final String limitText;
    private final Integer limit;

    public PesticideUsageSummaryRow(String label, long count, String limitText, Integer limit) {
        this.label = label;
        this.count = count;
        this.limitText = limitText;
        this.limit = limit;
    }

    public String getLabel() {
        return label;
    }

    public long getCount() {
        return count;
    }

    /** The registered usage-count text as stored in the master, may be null. */
    public String getLimitText() {
        return limitText;
    }

    /** The parsed application limit, or null when none could be parsed. */
    public Integer getLimit() {
        return limit;
    }

    public boolean isExceeded() {
        return limit != null && count > limit;
    }
}
