package kg.ecla.techmarket.util;

import java.math.BigDecimal;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAccessor;
import java.util.Locale;

/**
 * Display formatting shared by all screens, in the way of the current language: "Dec 5, 2026" and "$1,199.99" in
 * English, "5 дек. 2026 г." and "$1 199,99" in Russian. The amounts are US dollars in every language.
 */
public final class Format {

    private static final long MEGABYTE = 1024 * 1024;

    private Format() {
    }

    private static Locale locale() {
        return Messages.language().locale();
    }

    /** @param parts what the text contains, for example "yMMMd"; their order depends on the language */
    private static String localized(String parts, TemporalAccessor date) {
        return DateTimeFormatter.ofLocalizedPattern(parts).withLocale(locale()).format(date);
    }

    public static String money(double amount) {
        return String.format(locale(), "$%,.2f", amount);
    }

    public static String money(BigDecimal amount) {
        return String.format(locale(), "$%,.2f", amount);
    }

    /** Whole dollars without cents, for chart axes: 2500 becomes "$2,500". */
    public static String moneyWhole(double amount) {
        return String.format(locale(), "$%,.0f", amount);
    }

    /** An amount as the user would type it into a field: 1199.90 becomes "1199.90", or "1199,90" in German. */
    public static String input(BigDecimal amount) {
        return amount.toPlainString().replace('.', DecimalFormatSymbols.getInstance(locale()).getDecimalSeparator());
    }

    /** A number of things: 12500 becomes "12,500". */
    public static String number(long number) {
        return String.format(locale(), "%,d", number);
    }

    /** "2026-05" becomes "May 2026". */
    public static String month(String yearMonth) {
        return localized("yMMM", YearMonth.parse(yearMonth));
    }

    /** "2026-12-05" becomes "Dec 5". */
    public static String day(String isoDate) {
        return localized("MMMd", LocalDate.parse(isoDate));
    }

    /** 2026-12-05 becomes "Dec 5, 2026". */
    public static String date(LocalDate date) {
        return localized("yMMMd", date);
    }

    /** The same for a date as the database stores it; anything else that a database may contain stays as it is. */
    public static String date(String isoDate) {
        try {
            return date(LocalDate.parse(isoDate));
        } catch (DateTimeParseException e) {
            return isoDate;
        }
    }

    /** 2026-12-05T09:07 becomes "Dec 5, 2026 09:07". */
    public static String dateTime(LocalDateTime time) {
        return date(time.toLocalDate()) + " " + DateTimeFormatter.ofPattern("HH:mm", locale()).format(time);
    }

    /** 49152 becomes "48 KB", 1572864 becomes "1.5 MB". */
    public static String fileSize(long bytes) {
        return bytes < MEGABYTE ? Messages.get("format.kilobytes", number(bytes / 1024))
                : Messages.get("format.megabytes", String.format(locale(), "%.1f", (double) bytes / MEGABYTE));
    }
}
