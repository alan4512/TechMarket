package kg.ecla.techmarket.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/** The two formats added for the Settings page; the others are checked by the tests of their screens. */
class FormatTest {

    @Test
    void dateTimeIsEnglishWithA24HourClock() {
        assertEquals("Dec 5, 2026 09:07", Format.dateTime(LocalDateTime.parse("2026-12-05T09:07:59")));
        assertEquals("Mar 31, 2027 23:00", Format.dateTime(LocalDateTime.parse("2027-03-31T23:00:00")));
    }

    @Test
    void fileSizeSwitchesToMegabytes() {
        assertEquals("48 KB", Format.fileSize(49_152));
        assertEquals("1023 KB", Format.fileSize(1_048_575));
        assertEquals("1.0 MB", Format.fileSize(1_048_576));
        assertEquals("1.5 MB", Format.fileSize(1_572_864));
    }
}
