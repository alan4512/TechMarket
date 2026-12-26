package kg.ecla.techmarket.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.FileChannel;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import kg.ecla.techmarket.dao.DashboardDao;
import kg.ecla.techmarket.dao.UserDao;
import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.DatabaseCopy;
import kg.ecla.techmarket.db.DatabaseValidator;
import kg.ecla.techmarket.db.InvalidDatabaseException;
import kg.ecla.techmarket.db.SqlErrors;
import kg.ecla.techmarket.model.BackupResult;

/**
 * Backup and restore of the whole database.
 * <p>
 * A backup is one ordinary SQLite file. Phones and addresses stay encrypted in it, because their ciphertext is
 * copied as it is; the key is never written anywhere.
 * <p>
 * A restore replaces the current database in three steps: {@link #openBackup} checks a private copy of the chosen
 * file, the user confirms, and {@link #restore} writes that copy into the database in one SQLite transaction. Until
 * that transaction is complete, the current data is untouched.
 * <p>
 * The messages of the ValidationException and DataAccessException thrown here are safe to show to the user.
 */
public class BackupService {

    private static final String EXTENSION = ".db";
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    /** For the app's own open connections, which normally live for milliseconds. */
    private static final Duration PATIENCE = Duration.ofSeconds(5);
    /** SQLite may keep the latest records, or the undo data of an interrupted write, in these files. */
    private static final List<String> COMPANIONS = List.of("-wal", "-journal");

    private static final String IN_USE = "The database is in use. Close other TechMarket windows and other programs "
            + "that use it, then try again. Nothing was changed.";
    private static final String NOT_RESTORED = "The backup could not be restored. The current data was not changed. "
            + "Check that the disk has free space and try again.";

    private final Database database;
    private final AuthService auth;
    private final Clock clock;
    private final Duration patience;
    private volatile BackupResult lastBackup;

    public BackupService(Database database, AuthService auth) {
        this(database, auth, Clock.systemDefaultZone(), PATIENCE);
    }

    BackupService(Database database, AuthService auth, Clock clock, Duration patience) {
        this.database = database;
        this.auth = auth;
        this.clock = clock;
        this.patience = patience;
    }

    /** For example {@code techmarket-backup-2026-12-26_15-40-12.db}. */
    public String suggestedFileName() {
        return "techmarket-backup-" + timestamp() + EXTENSION;
    }

    /** The file a backup is really saved to: a name without {@code .db} gets it. */
    public static Path withExtension(Path chosen) {
        String name = chosen.getFileName().toString();
        return name.toLowerCase(Locale.ROOT).endsWith(EXTENSION) ? chosen : chosen.resolveSibling(name + EXTENSION);
    }

    /** The last backup saved since the app was started. */
    public Optional<BackupResult> lastBackup() {
        return Optional.ofNullable(lastBackup);
    }

    /**
     * Saves a checked copy of the current database.
     *
     * @param replaceExisting true only if the user agreed to replace the file that already has this name
     * @throws ValidationException if the target is refused or the current database is damaged
     * @throws DataAccessException if the database cannot be read or the file cannot be written
     */
    public BackupResult createBackup(Path chosen, boolean replaceExisting) throws ValidationException {
        Path target = withExtension(chosen).toAbsolutePath();
        try (TemporaryDatabase copy = new TemporaryDatabase(dataFolder())) {
            if (isCurrentDatabase(target)) {
                throw new ValidationException(
                        "TechMarket is working with this file. Choose another name or folder for the backup.");
            }
            DatabaseCopy.toSingleFile(database, copy.file());
            DatabaseValidator.validate(copy.file());
            save(copy.file(), target, replaceExisting);
            lastBackup = new BackupResult(target, Files.size(target), LocalDateTime.now(clock));
            return lastBackup;
        } catch (InvalidDatabaseException e) {
            throw new ValidationException("The backup was not saved, because the copy of the current database "
                    + "did not pass the check. " + e.reason().text());
        } catch (FileAlreadyExistsException e) {
            throw new ValidationException("A file with this name already exists. It was not changed.");
        } catch (IOException e) {
            throw new DataAccessException("The backup could not be saved. Check that the folder still exists, "
                    + "that you may write to it and that there is enough free space.", e);
        } catch (SQLException e) {
            throw new DataAccessException("The backup was not created, because the database could not be read. "
                    + "Try again in a moment.", e);
        }
    }

    /**
     * Checks a private copy of the chosen file. Neither that file nor the current database is changed.
     *
     * @throws ValidationException if the file is not a complete, undamaged backup that this version can use
     * @throws DataAccessException if the file cannot be read or copied
     */
    public StagedBackup openBackup(Path chosen) throws ValidationException {
        TemporaryDatabase copy = null;
        StagedBackup result = null;
        try {
            if (isCurrentDatabase(chosen)) {
                throw new ValidationException("TechMarket is working with this file already. Choose a backup.");
            }
            copy = new TemporaryDatabase(dataFolder());
            copyWithCompanions(chosen, copy.file());
            DatabaseValidator.validate(copy.file());

            Database backup = new Database(copy.file());
            backup.initSchema(); // as at every start of the app: adds what a backup from an older version lacks
            DatabaseCopy.makeSingleFile(backup);
            DashboardDao counts = new DashboardDao(backup);
            result = new StagedBackup(chosen.getFileName().toString(), copy, new UserDao(backup).usernames(),
                    counts.countRows("products"), counts.countRows("customers"), counts.countRows("orders"));
            return result;
        } catch (InvalidDatabaseException e) {
            throw new ValidationException("This file cannot be restored. " + e.reason().text()
                    + " Nothing was changed.");
        } catch (IOException | SQLException | DataAccessException e) {
            throw new DataAccessException("The file could not be read or copied. Check that it still exists and that "
                    + "the disk has free space. Nothing was changed.", e);
        } finally {
            if (copy != null && result == null) {
                copy.close();
            }
        }
    }

    /**
     * Replaces the current database with the backup and signs out. The previous database is kept as a file next to
     * it, which can be restored like any other backup.
     * <p>
     * If this method throws, nothing was replaced: the current database and the session are unchanged.
     *
     * @return the file with the previous database
     * @throws ValidationException if the checked copy is not there any more
     * @throws DataAccessException if the database is in use or cannot be written
     */
    public Path restore(StagedBackup backup) throws ValidationException {
        try (backup) {
            // Once more, at the last moment. The user may have taken long to answer, and SQLite would open a copy that
            // was deleted meanwhile as a new, empty database, which must never replace the current one.
            DatabaseValidator.validate(backup.file());
            return database.exclusively(patience, () -> {
                Path previous = keepCurrentDatabase();
                try (Connection source = new Database(backup.file()).getConnection()) {
                    DatabaseCopy.copy(source, database.file());
                } catch (SQLException e) {
                    if (SqlErrors.isBusy(e)) {
                        Files.deleteIfExists(previous); // SQLite never started to write, so this copy has no use
                    }
                    throw e;
                }
                // Still inside the exclusive work: nobody can open the restored database with the old session's key.
                auth.logout();
                return previous;
            });
        } catch (InvalidDatabaseException | NoSuchFileException e) {
            throw new ValidationException("The checked copy of the backup is no longer there. Choose the backup again. "
                    + "Nothing was changed.");
        } catch (SQLException e) {
            throw new DataAccessException(SqlErrors.isBusy(e) ? IN_USE : NOT_RESTORED, e);
        } catch (IOException e) {
            throw new DataAccessException(NOT_RESTORED, e);
        }
    }

    /** A copy of the current database as it is, even if it is damaged, under a name that does not exist yet. */
    private Path keepCurrentDatabase() throws IOException, SQLException {
        Path kept = Files.createFile(dataFolder().resolve("techmarket-before-restore-" + timestamp() + EXTENSION));
        try {
            DatabaseCopy.toSingleFile(database, kept);
            return kept;
        } catch (SQLException e) {
            Files.deleteIfExists(kept);
            throw e;
        }
    }

    /** Writes next to the target first, so that a full disk or a removed drive never leaves half a backup there. */
    private static void save(Path copy, Path target, boolean replaceExisting) throws IOException {
        Path part = Files.createTempFile(target.getParent(), "techmarket-", ".part");
        try {
            Files.copy(copy, part, StandardCopyOption.REPLACE_EXISTING);
            try (FileChannel written = FileChannel.open(part, StandardOpenOption.WRITE)) {
                written.force(true); // on a USB drive, "saved" must mean that the data has arrived there
            }
            if (replaceExisting) {
                Files.move(part, target, StandardCopyOption.ATOMIC_MOVE); // if this fails, the old file is still there
            } else {
                Files.move(part, target); // fails if there is a file with this name
            }
        } finally {
            Files.deleteIfExists(part);
        }
    }

    private static void copyWithCompanions(Path chosen, Path copy) throws IOException {
        copyContent(chosen, copy);
        for (String companion : COMPANIONS) {
            Path extra = Path.of(chosen + companion);
            if (Files.exists(extra)) {
                copyContent(extra, Path.of(copy + companion));
            }
        }
    }

    /** Copies only the bytes. Files.copy(Path, Path) can also copy a read-only attribute, and SQLite must write here. */
    private static void copyContent(Path from, Path to) throws IOException {
        try (InputStream in = Files.newInputStream(from)) {
            Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private boolean isCurrentDatabase(Path file) throws IOException {
        return Files.exists(file) && Files.isSameFile(file, database.file());
    }

    private Path dataFolder() {
        return database.file().getParent();
    }

    private String timestamp() {
        return LocalDateTime.now(clock).format(TIMESTAMP);
    }
}
