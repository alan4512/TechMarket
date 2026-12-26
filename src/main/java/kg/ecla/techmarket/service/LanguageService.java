package kg.ecla.techmarket.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.Messages;

/**
 * Remembers the language of the interface in {@code settings.properties}, in the folder of the database. It is
 * not in the database itself, because the sign-in screen needs it as well and a restored backup must not change it.
 */
public final class LanguageService {

    static final String FILE_NAME = "settings.properties";
    private static final String LANGUAGE = "language";

    private final Path file;

    /** @param database the database file; the settings are kept next to it */
    public LanguageService(Path database) {
        file = database.resolveSibling(FILE_NAME);
    }

    /** At the start of the app: the language chosen earlier, or that of Windows if none was chosen yet. */
    public void start() {
        Messages.use(Language.of(read().getProperty(LANGUAGE, "").strip()).orElseGet(Language::ofSystem));
    }

    /**
     * Changes the language and remembers it for the next start.
     *
     * @return false if it could not be saved; the language is then used only until the app is closed
     */
    public boolean choose(Language language) {
        Messages.use(language);
        Properties settings = read();
        settings.setProperty(LANGUAGE, language.tag());
        try {
            write(settings);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** No settings if there is no file yet, or if it cannot be read: a damaged file must not stop the app. */
    private Properties read() {
        Properties settings = new Properties();
        if (Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                settings.load(in);
            } catch (IOException | IllegalArgumentException e) {
                return new Properties();
            }
        }
        return settings;
    }

    /** Written to another file first, so that the settings are never half written. */
    private void write(Properties settings) throws IOException {
        Files.createDirectories(file.getParent());
        Path complete = Files.createTempFile(file.getParent(), "settings", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(complete)) {
                settings.store(out, "TechMarket settings");
            }
            Files.move(complete, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(complete);
        }
    }
}
