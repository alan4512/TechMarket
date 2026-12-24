package kg.ecla.techmarket.util;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Display formatting shared by all screens. */
public final class Format {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private Format() {
    }

    public static String money(double amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }

    public static String money(BigDecimal amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }

    /** Whole dollars without cents, for chart axes: 2500 becomes "$2,500". */
    public static String moneyWhole(double amount) {
        return String.format(Locale.US, "$%,.0f", amount);
    }

    /** "2026-05" becomes "May 2026". */
    public static String month(String yearMonth) {
        return YearMonth.parse(yearMonth).format(MONTH);
    }
}
