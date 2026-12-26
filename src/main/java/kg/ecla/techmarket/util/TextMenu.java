package kg.ecla.techmarket.util;

import javafx.event.EventTarget;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ContextMenuEvent;

/**
 * The menu that a right click opens in a text field: Cut, Copy, Paste... JavaFX has such a menu itself, but not in
 * all languages of the app, and it follows the language of Windows.
 */
final class TextMenu {

    private TextMenu() {
    }

    /** For every text field of the window, also those that are added later. */
    static void install(Scene scene) {
        // A filter runs before the field itself, which then finds that it has a menu and does not open its own.
        scene.addEventFilter(ContextMenuEvent.CONTEXT_MENU_REQUESTED, event -> {
            TextInputControl field = fieldOf(event.getTarget());
            if (field != null) {
                field.setContextMenu(create(field));
            }
        });
    }

    /** The field that was clicked; the target is the text inside it. */
    private static TextInputControl fieldOf(EventTarget target) {
        Node node = target instanceof Node clicked ? clicked : null;
        while (node != null && !(node instanceof TextInputControl)) {
            node = node.getParent();
        }
        return (TextInputControl) node;
    }

    static ContextMenu create(TextInputControl field) {
        boolean nothingSelected = field.getSelection().getLength() == 0;
        boolean secret = field instanceof PasswordField;
        return new ContextMenu(
                item("edit.undo", field::undo, !field.isUndoable()),
                item("edit.redo", field::redo, !field.isRedoable()),
                new SeparatorMenuItem(),
                item("edit.cut", field::cut, nothingSelected || secret),
                item("edit.copy", field::copy, nothingSelected || secret),
                item("edit.paste", field::paste, !Clipboard.getSystemClipboard().hasString()),
                item("edit.delete", () -> field.replaceSelection(""), nothingSelected),
                new SeparatorMenuItem(),
                item("edit.selectAll", field::selectAll, field.getLength() == 0));
    }

    private static MenuItem item(String key, Runnable action, boolean disabled) {
        MenuItem item = new MenuItem(Messages.get(key));
        item.setOnAction(e -> action.run());
        item.setDisable(disabled);
        return item;
    }
}
