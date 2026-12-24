package kg.ecla.techmarket.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Objects;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

import kg.ecla.techmarket.service.AppContext;

/** Swaps the root of the single application scene between login, registration and the main shell. */
public final class Navigator {

    private static final String FXML_BASE = "/kg/ecla/techmarket/fxml/";
    private static Scene scene;

    private Navigator() {
    }

    public static void init(Scene appScene) {
        scene = appScene;
    }

    /** First run (no users) goes to registration, otherwise to login. */
    public static void showStart() {
        if (AppContext.auth().hasUsers()) {
            showLogin(null);
        } else {
            showRegister();
        }
    }

    public static void showLogin(String notice) {
        FXMLLoader loader = loader("login.fxml");
        scene.setRoot(load(loader));
        ((kg.ecla.techmarket.controller.LoginController) loader.getController()).setNotice(notice);
    }

    public static void showRegister() {
        scene.setRoot(load(loader("register.fxml")));
    }

    public static void showMain() {
        scene.setRoot(load(loader("main.fxml")));
    }

    public static FXMLLoader loader(String fxmlName) {
        URL url = Objects.requireNonNull(Navigator.class.getResource(FXML_BASE + fxmlName),
                fxmlName + " not found");
        return new FXMLLoader(url);
    }

    public static Parent load(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + loader.getLocation(), e);
        }
    }
}
