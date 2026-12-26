package kg.ecla.techmarket.model;

import kg.ecla.techmarket.util.Messages;

/** The date filters of the Reports page. Every period but ALL_TIME ends today; days are the computer's local days. */
public enum ReportPeriod {
    TODAY("period.today"),
    LAST_7_DAYS("period.last7Days"),
    LAST_30_DAYS("period.last30Days"),
    THIS_MONTH("period.thisMonth"),
    ALL_TIME("period.allTime");

    private final String labelKey;

    ReportPeriod(String labelKey) {
        this.labelKey = labelKey;
    }

    /** The name to show, in the current language. */
    public String label() {
        return Messages.get(labelKey);
    }

    @Override
    public String toString() {
        return label();
    }
}
