package kg.ecla.techmarket.model;

/** The date filters of the Reports page. Every period but ALL_TIME ends today; days are the computer's local days. */
public enum ReportPeriod {
    TODAY("Today"),
    LAST_7_DAYS("Last 7 days"),
    LAST_30_DAYS("Last 30 days"),
    THIS_MONTH("This month"),
    ALL_TIME("All time");

    private final String label;

    ReportPeriod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
