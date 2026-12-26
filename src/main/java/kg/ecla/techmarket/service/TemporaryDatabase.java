package kg.ecla.techmarket.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * A database file that exists only while a backup is made or restored. It is kept in the app's data folder, next to
 * the real database, because it holds the same private data.
 */
final class TemporaryDatabase implements AutoCloseable {

    /** The file itself and everything SQLite may put next to it. */
    private static final List<String> SUFFIXES = List.of("", "-wal", "-shm", "-journal");

    private final Path file;

    /** Creates an empty file with a new, unused name. */
    TemporaryDatabase(Path folder) throws IOException {
        file = Files.createTempFile(folder, "techmarket-", ".tmp");
        file.toFile().deleteOnExit(); // in case the app is closed before close() is called
    }

    Path file() {
        return file;
    }

    @Override
    public void close() {
        for (String suffix : SUFFIXES) {
            try {
                Files.deleteIfExists(Path.of(file + suffix));
            } catch (IOException e) {
                // For example held by a virus scanner. The backup or restore is not affected; it is deleted at exit.
            }
        }
    }
}
