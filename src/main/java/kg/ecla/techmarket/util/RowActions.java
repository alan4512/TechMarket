package kg.ecla.techmarket.util;

import java.util.function.Consumer;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;

/**
 * Edit and delete for the rows of a table, the same way on every page: buttons for "Edit" and "Delete" in
 * the actions column, double-click or Enter to edit the row, the Delete key to delete it.
 */
public final class RowActions {

    private RowActions() {
    }

    /** @param actionsColumn the column that shows the buttons; its cell value is the row item itself */
    public static <T> void install(TableView<T> table, TableColumn<T, T> actionsColumn,
                                   Consumer<T> onEdit, Consumer<T> onDelete) {
        actionsColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        actionsColumn.setCellFactory(column -> new ActionsCell<>(onEdit, onDelete));
        installKeys(table, onEdit, onDelete);
    }

    /**
     * Double-click or Enter opens the row ({@code onOpen}); the Delete key calls {@code onDelete}, unless it is
     * null. {@link #install} uses it; the Orders page uses it alone, with its own row buttons.
     */
    public static <T> void installKeys(TableView<T> table, Consumer<T> onOpen, Consumer<T> onDelete) {
        table.setRowFactory(t -> doubleClickToOpen(onOpen));
        table.setOnKeyPressed(event -> {
            T selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                return;
            }
            if (event.getCode() == KeyCode.DELETE && onDelete != null) {
                onDelete.accept(selected);
            } else if (event.getCode() == KeyCode.ENTER) {
                onOpen.accept(selected);
            }
        });
    }

    private static <T> TableRow<T> doubleClickToOpen(Consumer<T> onOpen) {
        TableRow<T> row = new TableRow<>();
        row.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && !row.isEmpty()) {
                onOpen.accept(row.getItem());
            }
        });
        return row;
    }

    /**
     * A button in a table row. It shows only its icon, because the width of a text depends on the language; the
     * text is in the tooltip, and screen readers get it as well.
     */
    public static Button button(Icon.Symbol symbol, String text, String... styleClasses) {
        Button button = new Button(text, new Icon(symbol));
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        button.setTooltip(new Tooltip(text));
        button.getStyleClass().add("table-action");
        button.getStyleClass().addAll(styleClasses);
        return button;
    }

    /** "Edit" and "Delete" buttons in every row. */
    private static final class ActionsCell<T> extends TableCell<T, T> {
        private final HBox buttons;

        ActionsCell(Consumer<T> onEdit, Consumer<T> onDelete) {
            Button editButton = button(Icon.Symbol.EDIT, Messages.get("button.edit"), "edit-action");
            editButton.setOnAction(e -> onEdit.accept(getItem()));
            Button deleteButton = button(Icon.Symbol.DELETE, Messages.get("button.delete"),
                    "table-action-danger", "delete-action");
            deleteButton.setOnAction(e -> onDelete.accept(getItem()));
            buttons = new HBox(6, editButton, deleteButton);
            buttons.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            setGraphic(empty || item == null ? null : buttons);
        }
    }
}
