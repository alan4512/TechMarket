package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.Messages;

/** The chosen language is remembered next to the database, and nothing about that file can stop the app. */
class LanguageServiceTest {

    @TempDir Path tempDir;
    private final Locale windows = Locale.getDefault(Locale.Category.DISPLAY);
    private Path database;
    private Path settings;

    @BeforeEach
    void setUp() {
        Locale.setDefault(Locale.Category.DISPLAY, Locale.forLanguageTag("ky-KG"));
        database = tempDir.resolve("data").resolve("techmarket.db");
        settings = tempDir.resolve("data").resolve("settings.properties");
    }

    @AfterEach
    void restore() {
        Locale.setDefault(Locale.Category.DISPLAY, windows);
        Messages.use(Language.EN);
    }

    /** What the app does when it is started again: nothing is left in memory, only the file. */
    private Language languageAfterStart() {
        Messages.use(Language.EN);
        new LanguageService(database).start();
        return Messages.language();
    }

    @Test
    void theFirstStartTakesTheLanguageOfWindowsAndWritesNothing() {
        assertEquals(Language.KY, languageAfterStart());
        assertFalse(Files.exists(settings));
    }

    @ParameterizedTest
    @EnumSource
    void theChosenLanguageIsUsedAtOnceAndAfterTheNextStart(Language language) {
        assertTrue(new LanguageService(database).choose(language));
        assertEquals(language, Messages.language());
        assertEquals(language, languageAfterStart());
    }

    @Test
    void theLastChoiceCountsAndLeavesOneFile() throws IOException {
        new LanguageService(database).choose(Language.DE);
        new LanguageService(database).choose(Language.TR);
        assertEquals(Language.TR, languageAfterStart());
        try (Stream<Path> files = Files.list(settings.getParent())) {
            assertEquals(List.of(settings), files.toList(), "no temporary files stay behind");
        }
    }

    @Test
    void otherSettingsAreKept() throws IOException {
        Files.createDirectories(settings.getParent());
        Files.writeString(settings, "language=en\nother=value\n");
        new LanguageService(database).choose(Language.KK);
        assertTrue(Files.readAllLines(settings).containsAll(List.of("language=kk", "other=value")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "language=", "language=xx", "language=RU-ru", "\u0000\u0001garbage", "language=\\u12"})
    void aDamagedFileOrAnUnknownLanguageDoesNotStopTheApp(String content) throws IOException {
        Files.createDirectories(settings.getParent());
        Files.writeString(settings, content);
        assertEquals(Language.KY, languageAfterStart());
        assertTrue(new LanguageService(database).choose(Language.ZH), "and the next choice repairs it");
        assertEquals(Language.ZH, languageAfterStart());
    }

    @Test
    void aChoiceThatCannotBeSavedIsUsedUntilTheAppIsClosed() throws IOException {
        Files.writeString(tempDir.resolve("data"), "a file where the folder should be");
        assertFalse(new LanguageService(database).choose(Language.RU));
        assertEquals(Language.RU, Messages.language());
        assertEquals(Language.KY, languageAfterStart());
    }
}
