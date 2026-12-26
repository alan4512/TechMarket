package kg.ecla.techmarket.controller;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.Executors;

import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.fxml.FXML;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.model.BackupResult;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.BackupService;
import kg.ecla.techmarket.service.StagedBackup;
import kg.ecla.techmarket.service.ValidationException;
import kg.ecla.techmarket.util.Alerts;
import kg.ecla.techmarket.util.Async;
import kg.ecla.techmarket.util.Flash;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Navigator;

/**
 * Settings page: saves a backup of the database and restores one. This class only asks the user and shows how it
 * ended; {@link BackupService} does the work, on a worker thread.
 */
public class SettingsController {

    /** Everything on this page that opens a window. Tests replace it, because the real dialogs block. */
    interface Dialogs {
        /** @return where to save the backup, or empty if the user cancelled */
        Optional<Path> chooseTarget(String suggestedName);

        boolean confirmReplace(Path existing);

        /** @return the backup to restore, or empty if the user cancelled */
        Optional<Path> chooseBackup();

        boolean confirmRestore(StagedBackup backup);
    }

    @FXML private Button backupButton;
    @FXML private Button restoreButton;
    @FXML private Label lastBackupLabel;
    @FXML private Label resultLabel;

    private final ReadOnlyBooleanWrapper busy = new ReadOnlyBooleanWrapper();
    private BackupService service;
    private Dialogs dialogs = new WindowDialogs();

    @FXML
    private void initialize() {
        backupButton.disableProperty().bind(busy);
        restoreButton.disableProperty().bind(busy);
        Flash.hideWhenEmpty(resultLabel);
        Flash.hideWhenEmpty(lastBackupLabel);
        useService(AppContext.backups());
    }

    /** True from the start of a backup or restore until it ends, also while the user has to answer a question. */
    ReadOnlyBooleanProperty busyProperty() {
        return busy.getReadOnlyProperty();
    }

    /** Also for tests, which use a service that waits or fails. */
    void useService(BackupService newService) {
        service = newService;
        showLastBackup();
    }

    void setDialogs(Dialogs dialogs) {
        this.dialogs = dialogs;
    }

    @FXML
    private void onCreateBackup() {
        dialogs.chooseTarget(service.suggestedFileName()).map(BackupService::withExtension).ifPresent(target -> {
            start(backupButton, "Creating the backup…");
            Async.run(() -> Files.exists(target), exists -> createBackup(target, exists), this::onFailed);
        });
    }

    /** The system's save dialog may ask this question too, but not for a name that only now got its ".db". */
    private void createBackup(Path target, boolean exists) {
        if (exists && !dialogs.confirmReplace(target)) {
            finish("The backup was cancelled. The existing file was not changed.", "notice-label");
            return;
        }
        Async.run(() -> service.createBackup(target, exists), this::onBackupCreated, this::onFailed);
    }

    private void onBackupCreated(BackupResult backup) {
        finish("Backup saved: " + backup.file() + " (" + Format.fileSize(backup.size()) + ")", "notice-label");
        showLastBackup();
    }

    @FXML
    private void onRestoreBackup() {
        dialogs.chooseBackup().ifPresent(file -> {
            start(restoreButton, "Checking the file…");
            Async.run(() -> service.openBackup(file), this::onBackupChecked, this::onFailed);
        });
    }

    private void onBackupChecked(StagedBackup backup) {
        if (!dialogs.confirmRestore(backup)) {
            Async.run(Executors.callable(backup::close),
                    done -> finish("The restore was cancelled. Nothing was changed.", "notice-label"), this::onFailed);
            return;
        }
        restoreButton.setText("Restoring…");
        Async.run(() -> service.restore(backup), SettingsController::onRestored, this::onFailed);
    }

    /** The service has already ended the session, so there is nothing left to do here but to sign in again. */
    private static void onRestored(Path previousDatabase) {
        Navigator.showLogin("The backup was restored. Sign in with the username and password that were valid when it "
                + "was made. The previous data was kept in " + previousDatabase + "; to go back, restore that file.");
    }

    private void onFailed(Throwable error) {
        boolean explained = error instanceof ValidationException || error instanceof DataAccessException;
        finish(explained ? error.getMessage() : "An unexpected error occurred. Please try again.", "error-label");
    }

    /** The question asked before anything is replaced. */
    static String restoreQuestion(StagedBackup backup) {
        String accounts = backup.accounts().size() == 1
                ? "the username \"" + backup.accounts().get(0) + "\""
                : "one of the usernames " + String.join(", ", backup.accounts());
        return backup.name() + "\n" + amount(backup.products(), "product") + ", "
                + amount(backup.customers(), "customer") + ", " + amount(backup.orders(), "order") + "\n\n"
                + "All current data will be replaced with the data from this backup. Everything added after it was "
                + "made will be gone from TechMarket. The current data is kept in a separate file, so you can go "
                + "back to it.\n\n"
                + "You will be signed out. Sign in again with " + accounts + " and the password that was valid when "
                + "the backup was made. Close all other TechMarket windows first.";
    }

    private static String amount(int number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }

    private void start(Button button, String text) {
        busy.set(true);
        resultLabel.setText("");
        button.setText(text);
    }

    private void finish(String result, String styleClass) {
        busy.set(false);
        backupButton.setText("Create Backup");
        restoreButton.setText("Restore Backup");
        resultLabel.getStyleClass().setAll("label", styleClass);
        resultLabel.setText(result);
    }

    private void showLastBackup() {
        lastBackupLabel.setText(service.lastBackup()
                .map(b -> "Last backup since TechMarket was started: " + Format.dateTime(b.createdAt()) + ", "
                        + b.file().getFileName())
                .orElse(""));
    }

    private Window owner() {
        Scene scene = backupButton.getScene();
        return scene == null ? null : scene.getWindow();
    }

    /** The real dialogs: the file choosers of the system and the app's confirmation alerts. */
    private final class WindowDialogs implements Dialogs {
        @Override
        public Optional<Path> chooseTarget(String suggestedName) {
            FileChooser chooser = chooser("Create backup");
            chooser.setInitialFileName(suggestedName);
            return Optional.ofNullable(chooser.showSaveDialog(owner())).map(File::toPath);
        }

        @Override
        public boolean confirmReplace(Path existing) {
            return Alerts.confirmAction(owner(), "Replace the existing file?", "\"" + existing.getFileName()
                    + "\" already exists. Its content will be replaced with the new backup.", "Replace", "Keep file");
        }

        @Override
        public Optional<Path> chooseBackup() {
            return Optional.ofNullable(chooser("Restore backup").showOpenDialog(owner())).map(File::toPath);
        }

        @Override
        public boolean confirmRestore(StagedBackup backup) {
            return Alerts.confirmAction(owner(), "Restore this backup?", restoreQuestion(backup), "Restore", "Cancel");
        }

        private FileChooser chooser(String title) {
            FileChooser chooser = new FileChooser();
            chooser.setTitle(title);
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("TechMarket backups (*.db)", "*.db"));
            return chooser;
        }
    }
}
