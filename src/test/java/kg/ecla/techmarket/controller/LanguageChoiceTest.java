package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Labeled;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.User;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.AuthException;
import kg.ecla.techmarket.service.LanguageService;
import kg.ecla.techmarket.util.Language;
import kg.ecla.techmarket.util.LanguageBox;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;
import kg.ecla.techmarket.util.PseudoLanguage;

/** Choosing the language on the registration, sign-in and Settings screens, on a temporary database. */
class LanguageChoiceTest {

    @TempDir Path tempDir;
    private Path file;
    private Scene scene;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        Messages.use(Language.EN);
        file = tempDir.resolve("language.db");
        AppContext.initialize(new Database(file));
        scene = onFx(() -> {
            Scene s = new Scene(new StackPane(), 1240, 780);
            Navigator.applyTheme(s);
            Navigator.init(s);
            return s;
        });
        runFx(Navigator::showStart);
    }

    @AfterEach
    void tearDown() throws Exception {
        FxTestSupport.waitForBackgroundWork();
        Session.clear();
        PseudoLanguage.backToEnglish();
    }

    private static void register() throws Exception {
        AppContext.auth().register("admin", "password1".toCharArray(), "password1".toCharArray());
    }

    private Node node(String id) {
        if (scene.getRoot().lookup(id) == null) {
            scene.getRoot().applyCss(); // what is inside a scroll pane is found only after this
        }
        return scene.getRoot().lookup(id);
    }

    private String text(String id) throws Exception {
        return onFx(() -> node(id) instanceof TextInputControl field ? field.getText() : ((Labeled) node(id)).getText());
    }

    private void type(String id, String text) throws Exception {
        runFx(() -> ((TextInputControl) node(id)).setText(text));
    }

    /** Chooses the language as a user does and waits for the new screen. */
    private void choose(Language language) throws Exception {
        LanguageBox box = onFx(() -> (LanguageBox) node("#languageBox"));
        runFx(() -> box.setValue(language));
        waitUntil("the screen in " + language, () -> node("#languageBox") != box);
        assertEquals(language, onFx(() -> ((LanguageBox) node("#languageBox")).getValue()));
    }

    private static void waitUntil(String what, FxTestSupport.FxCall<Boolean> condition) throws Exception {
        long deadline = System.currentTimeMillis() + 15_000;
        while (!onFx(condition)) {
            assertTrue(System.currentTimeMillis() < deadline, "timed out waiting for " + what);
            Thread.sleep(20);
        }
    }

    @Test
    void registrationChangesAtOnceAndKeepsWhatWasTyped() throws Exception {
        type("#usernameField", "admin");
        type("#passwordField", "password1");
        type("#confirmField", "password2");

        choose(Language.DE);
        assertEquals("Administratorkonto anlegen", text("#headingLabel"));
        assertEquals(List.of("admin", "password1", "password2"),
                List.of(text("#usernameField"), text("#passwordField"), text("#confirmField")));
        runFx(() -> ((Button) node("#registerButton")).fire());
        waitUntil("the message", () -> node("#errorLabel").isVisible());
        assertEquals("Die Passwörter stimmen nicht überein", text("#errorLabel"));
    }

    @Test
    void theNoticeOnTheSignInScreenFollowsTheLanguageToo() throws Exception {
        type("#usernameField", "admin");
        type("#passwordField", "password1");
        type("#confirmField", "password1");
        runFx(() -> ((Button) node("#registerButton")).fire());
        waitUntil("the sign-in screen", () -> node("#loginButton") != null);
        assertEquals("Account created. Sign in as \"admin\".", text("#noticeLabel"));

        type("#usernameField", "adm");
        type("#passwordField", "pass");
        choose(Language.RU);
        assertEquals("Учётная запись создана. Войдите как «admin».", text("#noticeLabel"));
        assertEquals("Войти", text("#loginButton"));
        assertEquals("adm", text("#usernameField"));
        assertEquals("pass", text("#passwordField"));
    }

    @Test
    void theChoiceIsStillThereAfterTheNextStart() throws Exception {
        choose(Language.KY);
        assertTrue(Files.readString(tempDir.resolve("settings.properties")).contains("language=ky"));

        Messages.use(Language.EN); // nothing but the file is left of the first run
        Database database = new Database(file);
        new LanguageService(database.file()).start();
        AppContext.initialize(database);
        runFx(Navigator::showStart);
        assertEquals("Администратордун аккаунтун түзүңүз", text("#headingLabel"));
    }

    @Test
    void duringTheLockTheSecondsAreShownInTheNewLanguage() throws Exception {
        register();
        for (int i = 0; i < 5; i++) {
            try {
                AppContext.auth().login("admin", "wrong".toCharArray());
            } catch (AuthException expected) {
                // the fifth one starts the lock
            }
        }
        runFx(() -> Navigator.showLogin(null));
        assertTrue(text("#errorLabel").startsWith("Too many failed attempts"), text("#errorLabel"));
        choose(Language.TR);
        assertTrue(text("#errorLabel").startsWith("Çok fazla başarısız deneme"), text("#errorLabel"));
        assertTrue(onFx(() -> node("#loginButton").isDisabled()), "another language does not end the lock");
    }

    @Test
    void settingsChangeTheWholeWindowAndTheUserStaysSignedIn() throws Exception {
        register();
        AppContext.auth().login("admin", "password1".toCharArray());
        User user = Session.user();
        runFx(() -> Navigator.showMain().openSettings());
        assertEquals("Settings", text("#navSettings"));

        choose(Language.KK);
        assertEquals("Баптаулар", text("#navSettings"));
        assertEquals("Тапсырыстар", text("#navOrders"));
        assertEquals("Көшірме жасау", text("#backupButton"));
        assertTrue(onFx(() -> ((ToggleButton) node("#navSettings")).isSelected()), "the page stays open");
        assertFalse(onFx(() -> ((ToggleButton) node("#navDashboard")).isSelected()));
        assertSame(user, Session.user());

        runFx(() -> ((Button) node("#logoutButton")).fire());
        assertEquals("Кіру", text("#loginButton"), "and the sign-in screen after it");
    }

    @Test
    void chineseHasItsOwnFont() throws Exception {
        register();
        AppContext.auth().login("admin", "password1".toCharArray());
        runFx(() -> Navigator.showMain().openSettings());
        assertEquals("Segoe UI", font());
        choose(Language.ZH);
        assertEquals("Microsoft YaHei UI", font());
        choose(Language.EN);
        assertEquals("Segoe UI", font());
    }

    private String font() throws Exception {
        return onFx(() -> {
            scene.getRoot().applyCss();
            return ((Labeled) node("#navOrders")).getFont().getFamily();
        });
    }

    @Test
    void aChoiceThatCannotBeSavedIsExplained() throws Exception {
        register();
        AppContext.auth().login("admin", "password1".toCharArray());
        // A folder with this name cannot be replaced by the file.
        Files.createDirectories(tempDir.resolve("settings.properties").resolve("folder"));
        runFx(() -> Navigator.showMain().openSettings());
        choose(Language.DE);
        assertTrue(text("#resultLabel").startsWith("Die Sprache wurde geändert, konnte aber nicht"), text("#resultLabel"));
        assertTrue(onFx(() -> node("#resultLabel").getStyleClass().contains("error-label")));

        runFx(() -> Navigator.showLogin(null));
        choose(Language.RU);
        assertTrue(text("#errorLabel").startsWith("Язык изменён, но сохранить его"), text("#errorLabel"));
    }

    @Test
    void theKeyboardStartsInTheFormAndNotInTheChoiceOfTheLanguage() throws Exception {
        BorderPane side = onFx(() -> (BorderPane) node("#languageBox").getParent());
        assertEquals(List.of(side.getCenter(), side.getTop()), side.getChildrenUnmodifiable());
    }

    @Test
    void theMenuOfTextFieldsIsInTheLanguageToo() throws Exception {
        Messages.use(Language.RU);
        TextField text = new TextField("Laptop");
        PasswordField password = new PasswordField();
        password.setText("password1");
        runFx(() -> {
            scene.setRoot(new VBox(text, password));
            // The menu itself needs a window; here only what it would show.
            scene.addEventFilter(ContextMenuEvent.CONTEXT_MENU_REQUESTED, Event::consume);
            text.selectRange(0, 3);
            password.selectAll();
            rightClick(text);
            rightClick(password);
        });
        assertEquals(List.of("Отменить", "Повторить", "Вырезать", "Копировать", "Вставить", "Удалить", "Выделить всё"),
                items(text.getContextMenu()).stream().map(MenuItem::getText).toList());
        assertFalse(item(text, "Копировать").isDisable());
        assertTrue(item(password, "Копировать").isDisable(), "a password cannot be copied");
        assertTrue(item(password, "Вырезать").isDisable());

        runFx(() -> item(text, "Удалить").fire());
        assertEquals("top", text.getText());
        runFx(() -> item(text, "Выделить всё").fire());
        assertEquals("top", text.getSelectedText());
    }

    private static void rightClick(Node target) {
        Event.fireEvent(target, new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED, 0, 0, 0, 0, false, null));
    }

    private static List<MenuItem> items(ContextMenu menu) {
        return new ArrayList<>(menu.getItems().filtered(item -> item.getText() != null));
    }

    private static MenuItem item(TextInputControl field, String text) {
        return items(field.getContextMenu()).stream().filter(i -> text.equals(i.getText())).findFirst().orElseThrow();
    }
}
