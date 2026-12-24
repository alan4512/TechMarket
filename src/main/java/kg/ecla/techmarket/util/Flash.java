package kg.ecla.techmarket.util;

import javafx.animation.PauseTransition;
import javafx.scene.control.Label;
import javafx.util.Duration;

/** Short confirmation messages ("Product added") that disappear by themselves. */
public final class Flash {

    private static final Duration VISIBLE_FOR = Duration.seconds(3);

    private Flash() {
    }

    /** Shows the message in the label and clears it after 3 seconds. */
    public static void show(Label label, String message) {
        if (label.getProperties().get(Flash.class) instanceof PauseTransition previous) {
            previous.stop();
        }
        label.setText(message);
        PauseTransition hide = new PauseTransition(VISIBLE_FOR);
        hide.setOnFinished(e -> label.setText(""));
        label.getProperties().put(Flash.class, hide);
        hide.play();
    }

    /** Makes the label take no space while its text is empty. */
    public static void hideWhenEmpty(Label label) {
        label.visibleProperty().bind(label.textProperty().isNotEmpty());
        label.managedProperty().bind(label.visibleProperty());
    }
}
