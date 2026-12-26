package kg.ecla.techmarket.util;

import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListCell;

/** Chooses the language of the interface. On the sign-in screens and on the Settings page. */
public final class LanguageBox extends ComboBox<Language> {

    public LanguageBox() {
        getStyleClass().add("language-box");
        getItems().setAll(Language.values());
        setConverter(Converters.displayText(Language::nativeName));
        setButtonCell(new ChosenCell());
        setValue(Messages.language());
        setAccessibleText(Messages.get("language.title"));
    }

    /**
     * Called with another language after the user chose it. While the list is open, the arrow keys only move in
     * it, so the choice counts when it closes.
     */
    public void onChosen(Consumer<Language> action) {
        valueProperty().addListener((obs, old, now) -> report(action));
        showingProperty().addListener((obs, old, now) -> report(action));
    }

    /** Later, because the action replaces the screen with this control, which is still handling the click. */
    private void report(Consumer<Language> action) {
        if (isShowing()) {
            return;
        }
        Platform.runLater(() -> {
            if (getValue() != Messages.language()) {
                action.accept(getValue());
            }
        });
    }

    /** The chosen language with a globe, which also those recognise who cannot read the current language. */
    private static final class ChosenCell extends ListCell<Language> {
        private final Icon globe = new Icon(Icon.Symbol.LANGUAGE);

        @Override
        protected void updateItem(Language language, boolean empty) {
            super.updateItem(language, empty);
            setText(empty || language == null ? null : language.nativeName());
            setGraphic(globe);
        }
    }
}
