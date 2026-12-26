package kg.ecla.techmarket.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Dates, amounts and numbers in the way of each language. */
class FormatTest {

    @AfterEach
    void english() {
        PseudoLanguage.backToEnglish();
    }

    /** The forms that the Unicode CLDR gives; the space between the thousands is one that never ends a line. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "EN | Dec 5, 2026       | Dec 5   | Dec 2026       | $1,234,567.50 | $2,500 | 12,500 | 1199.90",
            "RU | 5 дек. 2026 г.    | 5 дек.  | дек. 2026 г.   | $1_234_567,50 | $2_500 | 12_500 | 1199,90",
            "KY | 2026-ж. 5-дек.    | 5-дек.  | 2026-ж. дек.   | $1_234_567,50 | $2_500 | 12_500 | 1199,90",
            "DE | 5. Dez. 2026      | 5. Dez. | Dez. 2026      | $1.234.567,50 | $2.500 | 12.500 | 1199,90",
            "ZH | 2026年12月5日     | 12月5日 | 2026年12月     | $1,234,567.50 | $2,500 | 12,500 | 1199.90",
            "TR | 5 Ara 2026        | 5 Ara   | Ara 2026       | $1.234.567,50 | $2.500 | 12.500 | 1199,90",
            "KK | 2026 ж. 5 жел.    | 5 жел.  | 2026 ж. жел.   | $1_234_567,50 | $2_500 | 12_500 | 1199,90"})
    void eachLanguageHasItsOwnWay(Language language, String date, String day, String month, String money,
                                  String wholeMoney, String number, String input) {
        Messages.use(language);
        assertEquals(date, plain(Format.date("2026-12-05")));
        assertEquals(date + " 09:07", plain(Format.dateTime(LocalDateTime.parse("2026-12-05T09:07:59"))));
        assertEquals(day, plain(Format.day("2026-12-05")));
        assertEquals(month, plain(Format.month("2026-12")));
        assertEquals(money.replace('_', '\u00a0'), Format.money(new BigDecimal("1234567.50")));
        assertEquals(money.replace('_', '\u00a0'), Format.money(1234567.5));
        assertEquals(wholeMoney.replace('_', '\u00a0'), Format.moneyWhole(2500));
        assertEquals(number.replace('_', '\u00a0'), Format.number(12_500));
        assertEquals(input, Format.input(new BigDecimal("1199.90")), "without thousands, as a user types it");
    }

    /** Between the parts of a date there may be a space that never ends a line. */
    private static String plain(String text) {
        return text.replaceAll("[\\u00a0\\u202f]", " ");
    }

    @Test
    void aDateThatIsNoneStaysAsItIs() {
        assertEquals("yesterday", Format.date("yesterday"));
    }

    @Test
    void theClockHas24Hours() {
        assertEquals("Mar 31, 2027 23:00", Format.dateTime(LocalDateTime.parse("2027-03-31T23:00:00")));
    }

    @Test
    void fileSizeSwitchesToMegabytes() {
        assertEquals("48 KB", Format.fileSize(49_152));
        assertEquals("1,023 KB", Format.fileSize(1_048_575));
        assertEquals("1.0 MB", Format.fileSize(1_048_576));
        assertEquals("1.5 MB", Format.fileSize(1_572_864));
        Messages.use(Language.RU);
        assertEquals("48 КБ", Format.fileSize(49_152));
        assertEquals("1,5 МБ", Format.fileSize(1_572_864));
    }
}
