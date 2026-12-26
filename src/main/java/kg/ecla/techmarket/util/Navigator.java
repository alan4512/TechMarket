package kg.ecla.techmarket.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import javafx.application.ColorScheme;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.DialogPane;

import kg.ecla.techmarket.controller.LoginController;
import kg.ecla.techmarket.controller.MainController;
import kg.ecla.techmarket.controller.RegisterController;
import kg.ecla.techmarket.service.AppContext;
import kg.ecla.techmarket.service.AuthService;

/** Swaps the root of the single application scene between login, registration and the main shell. */
public final class Navigator {

    private static final String FXML_BASE = "/kg/ecla/techmarket/fxml/";
    private static final String STYLESHEET = "/kg/ecla/techmarket/css/app.css";
    private static final String CHINESE_STYLESHEET = "/kg/ecla/techmarket/css/chinese.css";
    private static Scene scene;

    private Navigator() {
    }

    /** URL of the application stylesheet. */
    public static String stylesheet() {
        return resource(STYLESHEET);
    }

    private static String resource(String name) {
        return Objects.requireNonNull(Navigator.class.getResource(name), name + " not found").toExternalForm();
    }

    /** With the font of the current language. */
    private static List<String> stylesheets() {
        return Messages.language() == Language.ZH ? List.of(stylesheet(), resource(CHINESE_STYLESHEET)) : List.of(stylesheet());
    }

    /** The colours of the app for the main window, with a dark title bar where Windows supports it. */
    public static void applyTheme(Scene window) {
        window.getStylesheets().setAll(stylesheets());
        window.getPreferences().setColorScheme(ColorScheme.DARK);
    }

    /** The same for a dialog, which has its own window. */
    public static void applyTheme(DialogPane dialog) {
        dialog.getStylesheets().setAll(stylesheets());
        dialog.getScene().getPreferences().setColorScheme(ColorScheme.DARK);
        TextMenu.install(dialog.getScene());
    }

    public static void init(Scene appScene) {
        scene = appScene;
        TextMenu.install(scene);
    }

    /** Every screen is loaded anew, so it is in the current language; so must be the font. */
    private static <T> T show(FXMLLoader loader) {
        Parent screen = load(loader);
        if (!scene.getStylesheets().equals(stylesheets())) {
            applyTheme(scene);
        }
        scene.setRoot(screen);
        return loader.getController();
    }

    /** First run (no users) goes to registration, otherwise to login. */
    public static void showStart() {
        if (AppContext.auth().hasUsers()) {
            showLogin(null);
        } else {
            showRegister();
        }
    }

    /** @param notice a message above the form, or null; asked for again when the user changes the language there */
    public static LoginController showLogin(Supplier<String> notice) {
        LoginController controller = show(loader("login.fxml"));
        controller.setNotice(notice);
        return controller;
    }

    /**
     * Registration exists only for the first run. Once an account exists, this shows the login screen with
     * a message instead, whatever called it.
     *
     * @return the registration screen, or empty if the login screen is shown instead
     */
    public static Optional<RegisterController> showRegister() {
        if (AppContext.auth().hasUsers()) {
            showLogin(null).showError(Messages.get(AuthService.REGISTRATION_CLOSED));
            return Optional.empty();
        }
        return Optional.of(show(loader("register.fxml")));
    }

    public static MainController showMain() {
        return show(loader("main.fxml"));
    }

    /** Loads a screen; its {@code %key} texts come from {@link Messages} in the current language. */
    public static FXMLLoader loader(String fxmlName) {
        URL url = Objects.requireNonNull(Navigator.class.getResource(FXML_BASE + fxmlName),
                fxmlName + " not found");
        return new FXMLLoader(url, Messages.bundle());
    }

    public static Parent load(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + loader.getLocation(), e);
        }
    }
}
