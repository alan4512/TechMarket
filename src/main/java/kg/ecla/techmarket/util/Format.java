package kg.ecla.techmarket.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Display formatting shared by all screens. */
public final class Format {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm", Locale.ENGLISH);
    private static final long MEGABYTE = 1024 * 1024;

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

    /** "2026-12-05" becomes "Dec 5". */
    public static String day(String isoDate) {
        return LocalDate.parse(isoDate).format(DAY);
    }

    /** 2026-12-05 becomes "Dec 5, 2026". */
    public static String date(LocalDate date) {
        return date.format(DATE);
    }

    /** 2026-12-05T09:07 becomes "Dec 5, 2026 09:07". */
    public static String dateTime(LocalDateTime time) {
        return time.format(DATE_TIME);
    }

    /** 49152 becomes "48 KB", 1572864 becomes "1.5 MB". */
    public static String fileSize(long bytes) {
        return bytes < MEGABYTE ? bytes / 1024 + " KB" : String.format(Locale.US, "%.1f MB", (double) bytes / MEGABYTE);
    }
}
