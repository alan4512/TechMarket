package kg.ecla.techmarket.controller;

import static kg.ecla.techmarket.controller.FxTestSupport.onFx;
import static kg.ecla.techmarket.controller.FxTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextInputControl;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.db.OldDatabases;
import kg.ecla.techmarket.security.Session;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.AuthService;
import kg.ecla.techmarket.util.Messages;
import kg.ecla.techmarket.util.Navigator;
import kg.ecla.techmarket.util.PseudoLanguage;

/** The first-run registration and the login screen with the one-administrator rule, on a temporary database. */
class AuthScreensTest {

    @TempDir Path tempDir;
    private Database database;
    private Scene scene;

    @BeforeAll
    static void startFx() throws Exception {
        FxTestSupport.startFx();
    }

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("auth.db"));
        start(database);
    }

    @AfterEach
    void tearDown() throws Exception {
        // Registration, login and the Dashboard use the database on background threads. Let them finish first:
        // one that opened the database after JUnit had deleted it would create the file again, and the
        // temporary folder could not be removed.
        waitForBackgroundWork();
        Session.clear();
    }

    /** Async.run names its threads "techmarket-worker". */
    private static void waitForBackgroundWork() throws InterruptedException {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if ("techmarket-worker".equals(thread.getName())) {
                thread.join(15_000);
            }
        }
    }

    /** What App.start() does: open the database, then show registration or login. */
    private void start(Database db) throws Exception {
        AppContext.initialize(db);
        scene = onFx(() -> new Scene(new StackPane(), 1240, 780));
        Navigator.init(scene);
        runFx(Navigator::showStart);
    }

    private Parent root() throws Exception {
        return onFx(() -> scene.getRoot());
    }

    private static void registerAdmin() throws Exception {
        AppContext.auth().register("admin", "password1".toCharArray(), "password1".toCharArray());
    }

    private static boolean isLoginScreen(Parent page) {
        return page.lookup("#loginButton") != null && page.lookup("#confirmField") == null;
    }

    private static String text(Parent page, String id) throws Exception {
        return onFx(() -> ((Label) page.lookup(id)).getText());
    }

    private static boolean visible(Parent page, String id) throws Exception {
        return onFx(() -> page.lookup(id).isVisible());
    }

    private static void type(Parent page, String id, String value) {
        ((TextInputControl) page.lookup(id)).setText(value);
    }

    private static void fillRegistration(Parent page, String username) {
        type(page, "#usernameField", username);
        type(page, "#passwordField", "password1");
        type(page, "#confirmField", "password1");
    }

    /** Registration and login run on a background thread; waits until the condition holds on the JavaFX thread. */
    private static void waitUntil(String what, FxTestSupport.FxCall<Boolean> condition) throws Exception {
        long deadline = System.currentTimeMillis() + 15_000;
        while (System.currentTimeMillis() < deadline) {
            if (onFx(condition)) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    /** The registration form is closed: message shown, every input and the button disabled, way back offered. */
    private static void assertRegistrationClosed(Parent page) throws Exception {
        assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), text(page, "#errorLabel"));
        for (String id : List.of("#usernameField", "#passwordField", "#confirmField", "#registerButton")) {
            assertTrue(onFx(() -> page.lookup(id).isDisabled()), id + " must be disabled");
        }
        assertTrue(visible(page, "#backLink"));
    }

    @Test
    void theFirstRunCreatesTheAdministratorAccount() throws Exception {
        Parent registration = root();
        assertNotNull(registration.lookup("#confirmField"), "no account yet, so the app opens registration");
        assertEquals("Create the administrator account", text(registration, "#headingLabel"));
        assertFalse(visible(registration, "#backLink"), "nothing to go back to on the first run");
        assertFalse(visible(registration, "#errorLabel"));

        runFx(() -> {
            fillRegistration(registration, "admin");
            ((Button) registration.lookup("#registerButton")).fire();
        });
        waitUntil("the login screen", () -> isLoginScreen(scene.getRoot()));
        Parent login = root();
        assertEquals("Account created. Sign in as \"admin\".", text(login, "#noticeLabel"));
        assertFalse(visible(login, "#registerPrompt"), "no \"Create one\" once the account exists");
        assertEquals(1, AppContext.auth().accountCount());
    }

    @Test
    void onceTheAccountExistsTheLoginScreenHasNoRegistrationLink() throws Exception {
        registerAdmin();
        runFx(Navigator::showStart);
        Parent login = root();
        assertTrue(isLoginScreen(login));
        assertFalse(visible(login, "#registerPrompt"));
        assertFalse(onFx(() -> login.lookup("#registerPrompt").isManaged()), "it takes no space either");
        assertFalse(visible(login, "#accountsWarning"), "one account is the normal case");
    }

    @Test
    void neitherTheHiddenLinkNorTheNavigatorOpenRegistration() throws Exception {
        registerAdmin();
        runFx(Navigator::showStart);
        // Clicking the hidden link from code, as if the interface had been bypassed.
        runFx(() -> ((Hyperlink) scene.getRoot().lookup("#registerLink")).fire());
        Parent afterLink = root();
        assertTrue(isLoginScreen(afterLink), "still the login screen");
        assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), text(afterLink, "#errorLabel"));

        runFx(Navigator::showRegister);
        Parent afterNavigator = root();
        assertTrue(isLoginScreen(afterNavigator));
        assertEquals(Messages.get(AuthService.REGISTRATION_CLOSED), text(afterNavigator, "#errorLabel"));
        assertEquals(1, AppContext.auth().accountCount());
    }

    @Test
    void theRegistrationScreenLoadedDirectlyCannotCreateAnAccount() throws Exception {
        registerAdmin();
        Parent page = onFx(() -> Navigator.load(Navigator.loader("register.fxml")));
        assertRegistrationClosed(page);

        // Even with the button enabled again from code, the service refuses.
        runFx(() -> {
            page.lookup("#registerButton").setDisable(false);
            for (String id : List.of("#usernameField", "#passwordField", "#confirmField")) {
                page.lookup(id).setDisable(false);
            }
            fillRegistration(page, "clerk");
            ((Button) page.lookup("#registerButton")).fire();
        });
        waitUntil("the refusal", () -> page.lookup("#usernameField").isDisabled());
        assertRegistrationClosed(page);
        assertEquals(1, AppContext.auth().accountCount());

        runFx(() -> ((Hyperlink) page.lookup("#backLink")).fire());
        assertTrue(isLoginScreen(root()), "\"Back to sign in\" leads to the login screen");
    }

    @Test
    void twoWindowsRegisteringAtOnceOnTheFirstRunCreateOneAccount() throws Exception {
        twoWindowsRegisteringAtOnceCreateOneAccount();
    }

    private void twoWindowsRegisteringAtOnceCreateOneAccount() throws Exception {
        // Two registration screens, as in two windows of the app started on the same new database.
        Parent first = onFx(() -> Navigator.load(Navigator.loader("register.fxml")));
        Parent second = onFx(() -> Navigator.load(Navigator.loader("register.fxml")));
        runFx(() -> {
            fillRegistration(first, "admin");
            fillRegistration(second, "boss");
            ((Button) first.lookup("#registerButton")).fire();
            ((Button) second.lookup("#registerButton")).fire();
        });
        waitUntil("both windows to finish", () -> isLoginScreen(scene.getRoot())
                && (first.lookup("#usernameField").isDisabled() || second.lookup("#usernameField").isDisabled()));

        assertEquals(1, AppContext.auth().accountCount());
        boolean firstRefused = onFx(() -> first.lookup("#usernameField").isDisabled());
        boolean secondRefused = onFx(() -> second.lookup("#usernameField").isDisabled());
        assertTrue(firstRefused != secondRefused, "exactly one of the two windows is refused");
        assertRegistrationClosed(firstRefused ? first : second);
        String created = firstRefused ? "boss" : "admin";
        assertEquals("Account created. Sign in as \"" + created + "\".", text(root(), "#noticeLabel"));
    }

    /** The refusal is recognised by its type, not by its English text. */
    @Test
    void theSecondWindowIsRefusedInAnotherLanguageToo() throws Exception {
        PseudoLanguage.use();
        try {
            twoWindowsRegisteringAtOnceCreateOneAccount();
        } finally {
            PseudoLanguage.backToEnglish();
        }
    }

    @Test
    void signingOutLeadsToALoginScreenWithoutRegistration() throws Exception {
        registerAdmin();
        AppContext.auth().login("admin", "password1".toCharArray());
        runFx(Navigator::showMain);
        runFx(() -> ((Button) scene.getRoot().lookup(".logout-button")).fire());

        Parent login = root();
        assertTrue(isLoginScreen(login));
        assertFalse(Session.isActive());
        assertFalse(visible(login, "#registerPrompt"));
        runFx(Navigator::showRegister);
        assertTrue(isLoginScreen(root()), "logging out does not reopen registration");
    }

    @Test
    void afterARestartTheAdministratorSignsInAndRegistrationStaysClosed() throws Exception {
        registerAdmin();
        start(new Database(database.file())); // a new start of the app on the same file

        Parent login = root();
        assertTrue(isLoginScreen(login), "the app starts at the login screen, not at registration");
        assertFalse(visible(login, "#registerPrompt"));
        runFx(() -> {
            type(login, "#usernameField", "admin");
            type(login, "#passwordField", "password1");
            ((Button) login.lookup("#loginButton")).fire();
        });
        waitUntil("the main window", () -> scene.getRoot().lookup("#navDashboard") != null);
        assertEquals("admin", text(root(), "#userNameLabel"));
        assertTrue(Session.isActive());
    }

    @Test
    void anOlderDatabaseWithSeveralAccountsKeepsThemAndSaysSo() throws Exception {
        registerAdmin();
        OldDatabases.addAccountFromBeforeTheOneAccountRule(database, "clerk", "password2");
        runFx(Navigator::showStart);

        Parent login = root();
        assertTrue(isLoginScreen(login));
        assertTrue(visible(login, "#accountsWarning"));
        assertEquals(LoginController.multipleAccountsWarning(2), text(login, "#accountsWarning"));
        assertFalse(visible(login, "#registerPrompt"));
        assertEquals(2, AppContext.auth().accountCount(), "nothing was deleted");
        assertNull(login.lookup("#confirmField"));
    }
}
