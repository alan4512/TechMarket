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
import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.LanguageBox;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;

/**
 * Settings page: the language, and backups of the database. This class only asks the user and shows how it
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

    @FXML private LanguageBox languageBox;
    @FXML private Button backupButton;
    @FXML private Button restoreButton;
    @FXML private Label lastBackupLabel;
    @FXML private Label resultLabel;

    private final ReadOnlyBooleanWrapper busy = new ReadOnlyBooleanWrapper();
    private BackupService service;
    private Dialogs dialogs = new WindowDialogs();

    @FXML
    private void initialize() {
        languageBox.disableProperty().bind(busy);
        languageBox.onChosen(SettingsController::changeLanguage);
        backupButton.disableProperty().bind(busy);
        restoreButton.disableProperty().bind(busy);
        Flash.hideWhenEmpty(resultLabel);
        Flash.hideWhenEmpty(lastBackupLabel);
        useService(AppContext.backups());
    }

    /** Shows the whole window again in the other language, with this page open. */
    private static void changeLanguage(Language language) {
        boolean saved = AppContext.languages().choose(language);
        SettingsController next = Navigator.showMain().openSettings();
        next.languageBox.requestFocus();
        if (!saved) {
            next.finish(Messages.get("language.notSaved"), "error-label");
        }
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
            start(backupButton, Messages.get("settings.backup.busy"));
            Async.run(() -> Files.exists(target), exists -> createBackup(target, exists), this::onFailed);
        });
    }

    /** The system's save dialog may ask this question too, but not for a name that only now got its ".db". */
    private void createBackup(Path target, boolean exists) {
        if (exists && !dialogs.confirmReplace(target)) {
            finish(Messages.get("settings.backup.cancelled"), "notice-label");
            return;
        }
        Async.run(() -> service.createBackup(target, exists), this::onBackupCreated, this::onFailed);
    }

    private void onBackupCreated(BackupResult backup) {
        finish(Messages.get("settings.backup.done", backup.file(), Format.fileSize(backup.size())), "notice-label");
        showLastBackup();
    }

    @FXML
    private void onRestoreBackup() {
        dialogs.chooseBackup().ifPresent(file -> {
            start(restoreButton, Messages.get("settings.restore.checking"));
            Async.run(() -> service.openBackup(file), this::onBackupChecked, this::onFailed);
        });
    }

    private void onBackupChecked(StagedBackup backup) {
        if (!dialogs.confirmRestore(backup)) {
            Async.run(Executors.callable(backup::close),
                    done -> finish(Messages.get("settings.restore.cancelled"), "notice-label"), this::onFailed);
            return;
        }
        restoreButton.setText(Messages.get("settings.restore.busy"));
        Async.run(() -> service.restore(backup), SettingsController::onRestored, this::onFailed);
    }

    /** The service has already ended the session, so there is nothing left to do here but to sign in again. */
    private static void onRestored(Path previousDatabase) {
        Navigator.showLogin(() -> Messages.get("settings.restore.done", previousDatabase));
    }

    private void onFailed(Throwable error) {
        boolean explained = error instanceof ValidationException || error instanceof DataAccessException;
        finish(explained ? error.getMessage() : Messages.get("app.unexpectedError"), "error-label");
    }

    /** The question asked before anything is replaced. */
    static String restoreQuestion(StagedBackup backup) {
        String contents = Messages.get("settings.restore.contents", backup.name(),
                Messages.count("count.products", backup.products()),
                Messages.count("count.customers", backup.customers()),
                Messages.count("count.orders", backup.orders()));
        String signIn = Messages.get(backup.accounts().size() == 1
                ? "settings.restore.signIn" : "settings.restore.signInAny", String.join(", ", backup.accounts()));
        return contents + "\n\n" + Messages.get("settings.restore.replaces") + "\n\n" + signIn;
    }

    private void start(Button button, String text) {
        busy.set(true);
        resultLabel.setText("");
        button.setText(text);
    }

    private void finish(String result, String styleClass) {
        busy.set(false);
        backupButton.setText(Messages.get("settings.backup.button"));
        restoreButton.setText(Messages.get("settings.restore.button"));
        resultLabel.getStyleClass().setAll("label", styleClass);
        resultLabel.setText(result);
    }

    private void showLastBackup() {
        lastBackupLabel.setText(service.lastBackup()
                .map(b -> Messages.get("settings.backup.last",
                        Format.dateTime(b.createdAt()), b.file().getFileName()))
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
            FileChooser chooser = chooser(Messages.get("settings.backup.window"));
            chooser.setInitialFileName(suggestedName);
            return Optional.ofNullable(chooser.showSaveDialog(owner())).map(File::toPath);
        }

        @Override
        public boolean confirmReplace(Path existing) {
            return Alerts.confirmAction(owner(), Messages.get("settings.backup.replace.question"),
                    Messages.get("settings.backup.replace.text", existing.getFileName()),
                    Messages.get("settings.backup.replace.yes"), Messages.get("settings.backup.replace.no"));
        }

        @Override
        public Optional<Path> chooseBackup() {
            return Optional.ofNullable(chooser(Messages.get("settings.restore.window")).showOpenDialog(owner())).map(File::toPath);
        }

        @Override
        public boolean confirmRestore(StagedBackup backup) {
            return Alerts.confirmAction(owner(), Messages.get("settings.restore.question"), restoreQuestion(backup),
                    Messages.get("settings.restore.yes"), Messages.get("button.cancel"));
        }

        private FileChooser chooser(String title) {
            FileChooser chooser = new FileChooser();
            chooser.setTitle(title);
            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter(Messages.get("settings.files"), "*.db"));
            return chooser;
        }
    }
}
