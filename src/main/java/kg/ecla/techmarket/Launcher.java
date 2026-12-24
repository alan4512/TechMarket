package kg.ecla.techmarket;

/**
 * Plain entry point. jpackage and fat-jar launches need a main class that does not
 * extend javafx.application.Application, so this class simply delegates to {@link App}.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        App.main(args);
    }
}
