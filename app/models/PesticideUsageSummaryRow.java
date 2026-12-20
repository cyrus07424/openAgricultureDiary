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
    private final String usageTimeText;
    private final java.time.LocalDate lastApplicationDate;
    private final java.time.LocalDate earliestHarvestDate;

    public PesticideUsageSummaryRow(String label, long count, String limitText, Integer limit) {
        this(label, count, limitText, limit, null, null, null);
    }

    public PesticideUsageSummaryRow(String label, long count, String limitText, Integer limit,
                                    String usageTimeText,
                                    java.time.LocalDate lastApplicationDate,
                                    java.time.LocalDate earliestHarvestDate) {
        this.label = label;
        this.count = count;
        this.limitText = limitText;
        this.limit = limit;
        this.usageTimeText = usageTimeText;
        this.lastApplicationDate = lastApplicationDate;
        this.earliestHarvestDate = earliestHarvestDate;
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

    /** The registered usage-time text as stored in the master, may be null. */
    public String getUsageTimeText() {
        return usageTimeText;
    }

    /** The most recent application date recorded in the year, may be null. */
    public java.time.LocalDate getLastApplicationDate() {
        return lastApplicationDate;
    }

    /**
     * Last application date plus the registered pre-harvest interval,
     * or null when either side could not be determined.
     */
    public java.time.LocalDate getEarliestHarvestDate() {
        return earliestHarvestDate;
    }

    public boolean isExceeded() {
        return limit != null && count > limit;
    }
}
