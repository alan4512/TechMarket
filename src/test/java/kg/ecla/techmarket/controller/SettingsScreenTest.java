package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.dao.SalesData;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.DatabaseContent;
import kg.ecla.techmarket.db.OldDatabases;
import kg.ecla.techmarket.model.BackupResult;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.BackupService;
import kg.ecla.techmarket.service.StagedBackup;
import kg.ecla.techmarket.util.Navigator;

/**
 * Drives the real Settings page (FXML + controller + service + SQLite) on the JavaFX thread with a temporary
 * database. The dialogs are replaced, because the real ones wait for a person; no window is shown.
 */
class SettingsScreenTest {

    @TempDir Path tempDir;
    private Path file;
    private Path backups;
    private Scene scene;
    private Parent content;
    private SettingsController controller;
    private final FakeDialogs dialogs = new FakeDialogs();

    /** Answers like a user and remembers what was asked. */
    private static final class FakeDialogs implements SettingsController.Dialogs {
        private Path target;
        private Path backup;
        private boolean answer = true;
        private final List<String> asked = new ArrayList<>();

        @Override
        public Optional<Path> chooseTarget(String suggestedName) {
            asked.add("target, suggested " + suggestedName);
            return Optional.ofNullable(target);
        }

        @Override
        public boolean confirmReplace(Path existing) {
            asked.add("replace " + existing.getFileName());
            return answer;
        }

        @Override
        public Optional<Path> chooseBackup() {
            asked.add("backup");
            return Optional.ofNullable(backup);
        }

        @Override
        public boolean confirmRestore(StagedBackup staged) {
            asked.add(SettingsController.restoreQuestion(staged));
            return answer;
        }
    }

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        file = Files.createDirectory(tempDir.resolve("data")).resolve("techmarket.db");
        backups = Files.createDirectory(tempDir.resolve("backups"));
        Database database = new Database(file);
        AppContext.initialize(database);
        OldDatabases.addAccountFromBeforeTheOneAccountRule(database, "admin", "password1");
        SalesData sales = new SalesData(database);
        sales.order("2026-12-01", sales.customer("Aigul Bekova"), sales.product("Laptop", "1199.99").times(1));
        AppContext.auth().login("admin", "password1".toCharArray());
        scene = onFx(() -> new Scene(new StackPane(), 1240, 780));
        Navigator.init(scene);
        openPage();
    }

    @AfterEach
    void tearDown() {
        Session.clear();
    }

    private void openPage() throws Exception {
        FXMLLoader loader = Navigator.loader("settings.fxml");
        runFx(() -> {
            ScrollPane page = (ScrollPane) Navigator.load(loader);
            controller = loader.getController();
            controller.setDialogs(dialogs);
            content = (Parent) page.getContent();
            scene.setRoot(page);
        });
    }

    private Button button(String id) {
        return (Button) content.lookup("#" + id);
    }

    private Label label(String id) {
        return (Label) content.lookup("#" + id);
    }

    private void click(String id) throws Exception {
        runFx(() -> button(id).fire());
    }

    private String result() throws Exception {
        return onFx(() -> label("resultLabel").getText());
    }

    private boolean isError() throws Exception {
        return onFx(() -> label("resultLabel").getStyleClass().contains("error-label"));
    }

    private static void await(String what, Callable<Boolean> condition) throws Exception {
        long deadline = System.currentTimeMillis() + 15_000;
        while (!onFx(condition::call)) {
            assertTrue(System.currentTimeMillis() < deadline, "timed out waiting for " + what);
            Thread.sleep(20);
        }
    }

    private void awaitResult() throws Exception {
        await("the result", () -> !controller.busyProperty().get());
    }

    private void assertReadyForTheNextOperation() throws Exception {
        assertEquals("Create Backup", onFx(() -> button("backupButton").getText()));
        assertEquals("Restore Backup", onFx(() -> button("restoreButton").getText()));
        assertFalse(onFx(() -> button("backupButton").isDisabled() || button("restoreButton").isDisabled()));
    }

    private static List<String> names(Path folder) throws Exception {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString()).sorted().toList();
        }
    }

    private Path makeBackup() throws Exception {
        return AppContext.backups().createBackup(backups.resolve("backup.db"), false).file();
    }

    // ---------- backup ----------

    @Test
    void aNewPageShowsBothActionsAndNoResult() throws Exception {
        assertReadyForTheNextOperation();
        assertFalse(onFx(() -> label("resultLabel").isVisible()));
        assertFalse(onFx(() -> label("lastBackupLabel").isVisible()));
    }

    @Test
    void createBackupSavesTheChosenFileAndSaysSo() throws Exception {
        dialogs.target = backups.resolve("monday"); // typed without .db

        click("backupButton");
        awaitResult();

        Path saved = backups.resolve("monday.db");
        assertEquals("Backup saved: " + saved + " (" + Files.size(saved) / 1024 + " KB)", result());
        assertFalse(isError());
        assertTrue(onFx(() -> label("resultLabel").isVisible()));
        assertEquals(DatabaseContent.rows(file), DatabaseContent.rows(saved));
        assertEquals(1, dialogs.asked.size(), "a new file needs no question");
        assertTrue(dialogs.asked.get(0).matches(
                "target, suggested techmarket-backup-\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d\\.db"), dialogs.asked.get(0));
        assertReadyForTheNextOperation();
        assertTrue(Session.isActive());

        openPage(); // for example after visiting another page
        assertTrue(onFx(() -> label("lastBackupLabel").getText()).endsWith(", monday.db"));
        assertTrue(onFx(() -> label("lastBackupLabel").isVisible()));
    }

    @Test
    void cancellingTheSaveDialogDoesNothing() throws Exception {
        click("backupButton");

        assertEquals("", result());
        assertEquals(List.of(), names(backups));
        assertReadyForTheNextOperation();
    }

    @Test
    void anExistingFileIsReplacedOnlyAfterAsking() throws Exception {
        Path existing = Files.writeString(backups.resolve("monday.db"), "an older file");
        dialogs.target = backups.resolve("monday"); // the system's dialog cannot know that monday.db is meant

        dialogs.answer = false;
        click("backupButton");
        awaitResult();
        assertEquals("replace monday.db", dialogs.asked.get(1));
        assertEquals("The backup was cancelled. The existing file was not changed.", result());
        assertEquals("an older file", Files.readString(existing));
        assertReadyForTheNextOperation();

        dialogs.answer = true;
        click("backupButton");
        awaitResult();
        assertFalse(isError(), result());
        assertEquals(DatabaseContent.rows(file), DatabaseContent.rows(existing));
    }

    @Test
    void aFailedBackupShowsWhyAndTheButtonsWorkAgain() throws Exception {
        dialogs.target = backups.resolve("removed drive").resolve("backup.db");

        click("backupButton");
        awaitResult();

        assertTrue(isError());
        assertEquals("The backup could not be saved. Check that the folder still exists, that you may write to it and "
                + "that there is enough free space.", result());
        assertReadyForTheNextOperation();
    }

    /** A backup that takes as long as the test wants, and then fails in a way nobody expected. */
    private static final class SlowService extends BackupService {
        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch mayEnd = new CountDownLatch(1);
        private volatile boolean onFxThread;

        SlowService() {
            super(AppContext.database(), AppContext.auth());
        }

        @Override
        public BackupResult createBackup(Path chosen, boolean replaceExisting) {
            onFxThread = Platform.isFxApplicationThread();
            started.countDown();
            try {
                mayEnd.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("internal detail");
        }
    }

    @Test
    void whileItWorksTheWindowStaysAliveAndTheMenuIsLocked() throws Exception {
        FXMLLoader loader = Navigator.loader("main.fxml");
        SlowService slow = new SlowService();
        dialogs.target = backups.resolve("slow.db");
        Parent main = onFx(() -> {
            scene.setRoot(Navigator.load(loader));
            Parent root = scene.getRoot();
            ((ToggleButton) root.lookup("#navSettings")).fire();
            controller = (SettingsController) ((MainController) loader.getController()).pageController();
            controller.setDialogs(dialogs);
            controller.useService(slow);
            content = (Parent) ((ScrollPane) ((StackPane) root.lookup("#contentHost")).getChildren().get(0)).getContent();
            return root;
        });
        assertFalse(onFx(() -> main.lookup("#navProducts").isDisabled()));

        click("backupButton"); // returns at once, so the JavaFX thread is free
        assertTrue(slow.started.await(10, TimeUnit.SECONDS));
        assertFalse(slow.onFxThread, "the work must not run on the JavaFX thread");
        assertTrue(onFx(() -> button("backupButton").isDisabled() && button("restoreButton").isDisabled()));
        assertEquals("Creating the backup…", onFx(() -> button("backupButton").getText()));
        assertTrue(onFx(() -> main.lookup("#navProducts").isDisabled()), "leaving the page would lose the result");
        assertTrue(onFx(() -> content.lookup("#languageBox").isDisabled()), "another language would replace the page");
        assertTrue(onFx(() -> main.lookup(".logout-button").isDisabled()));

        slow.mayEnd.countDown();
        awaitResult();
        assertEquals("An unexpected error occurred. Please try again.", result(), "no internal detail");
        assertTrue(isError());
        assertReadyForTheNextOperation();
        assertFalse(onFx(() -> main.lookup("#navProducts").isDisabled()));

        // Another page has nothing to lock.
        runFx(() -> ((ToggleButton) main.lookup("#navCategories")).fire());
        assertFalse(onFx(() -> main.lookup("#navProducts").isDisabled()));
    }

    // ---------- restore ----------

    @Test
    void restoreAsksThenReplacesTheDataAndReturnsToTheLoginScreen() throws Exception {
        List<String> saved = DatabaseContent.rows(file);
        dialogs.backup = makeBackup();
        DatabaseContent.execute(file, "UPDATE products SET price = 1");
        byte[] key = Session.encryptionKey();

        click("restoreButton");
        await("the login screen", () -> scene.getRoot().lookup("#loginButton") != null);

        assertEquals(2, dialogs.asked.size());
        assertEquals("backup.db\n1 product, 1 customer, 1 order\n\nAll current data will be replaced with the data from "
                + "this backup. Everything added after it was made will be gone from TechMarket. The current data is kept "
                + "in a separate file, so you can go back to it.\n\nYou will be signed out. Sign in again with the "
                + "username \"admin\" and the password that was valid when the backup was made. Close all other "
                + "TechMarket windows first.", dialogs.asked.get(1));
        assertEquals(saved, DatabaseContent.rows(file));
        assertFalse(Session.isActive());
        assertArrayEquals(new byte[key.length], key, "the key was wiped from memory");
        String notice = onFx(() -> ((Label) scene.getRoot().lookup("#noticeLabel")).getText());
        assertTrue(notice.startsWith("The backup was restored. Sign in with the username and password that were valid "
                + "when it was made. The previous data was kept in " + file.resolveSibling("techmarket-before-restore-")), notice);
        assertEquals("", onFx(() -> ((Label) scene.getRoot().lookup("#errorLabel")).getText()));
    }

    @Test
    void cancellingTheQuestionChangesNothing() throws Exception {
        dialogs.backup = makeBackup();
        DatabaseContent.execute(file, "UPDATE products SET price = 1");
        byte[] before = Files.readAllBytes(file);
        dialogs.answer = false;

        click("restoreButton");
        awaitResult();

        assertEquals("The restore was cancelled. Nothing was changed.", result());
        assertFalse(isError());
        assertArrayEquals(before, Files.readAllBytes(file));
        assertEquals(List.of("techmarket.db"), names(file.getParent()));
        assertTrue(Session.isActive());
        assertReadyForTheNextOperation();
    }

    @Test
    void cancellingTheOpenDialogDoesNothing() throws Exception {
        click("restoreButton");

        assertEquals(List.of("backup"), dialogs.asked);
        assertEquals("", result());
        assertReadyForTheNextOperation();
    }

    @Test
    void aRefusedFileShowsWhyAndNoQuestionIsAsked() throws Exception {
        dialogs.backup = Files.writeString(backups.resolve("notes.db"), "not a database");
        byte[] before = Files.readAllBytes(file);

        click("restoreButton");
        awaitResult();

        assertEquals("This file cannot be restored. The file is not a TechMarket backup. Nothing was changed.", result());
        assertTrue(isError());
        assertEquals(List.of("backup"), dialogs.asked);
        assertArrayEquals(before, Files.readAllBytes(file));
        assertTrue(Session.isActive());
        assertReadyForTheNextOperation();
    }

    @Test
    void theQuestionNamesEveryAccountOfAnEarlyVersion() throws Exception {
        OldDatabases.addAccountFromBeforeTheOneAccountRule(AppContext.database(), "clerk", "password2");
        try (StagedBackup staged = AppContext.backups().openBackup(makeBackup())) {
            String question = SettingsController.restoreQuestion(staged);
            assertTrue(question.contains("Sign in again with one of the usernames admin, clerk and the password"), question);
        }
    }
}
