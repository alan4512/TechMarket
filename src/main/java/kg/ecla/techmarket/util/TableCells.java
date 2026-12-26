package kg.ecla.techmarket.util;

import java.math.BigDecimal;
import java.util.function.Function;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Cell;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumnBase;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.skin.TableColumnHeader;

/** Table cell looks shared by the pages: muted secondary text, optional free text on one line, formatted values. */
public final class TableCells {

    /** Style class for secondary cell text, such as an empty value or a count of 0. */
    public static final String MUTED = "cell-muted";

    /** Shown, muted, in place of an empty optional value. */
    public static final String DASH = "—";

    private TableCells() {
    }

    /**
     * Makes every column at least as wide as its heading, so that no heading is cut off: how long they are depends
     * on the language. The headings exist only once a table is shown, so they are measured then.
     */
    public static void fitHeadings(TableView<?>... tables) {
        for (TableView<?> table : tables) {
            table.skinProperty().addListener((obs, old, skin) -> Platform.runLater(() -> fitHeadings(table)));
        }
    }

    private static <S> void fitHeadings(TableView<S> table) {
        table.applyCss(); // the headings were just created; their padding belongs to their width
        for (Node node : table.lookupAll(".column-header")) {
            if (node instanceof TableColumnHeader header && header.getTableColumn() != null
                    && header.lookup(".label") instanceof Label heading) {
                TableColumnBase<?, ?> column = header.getTableColumn();
                double needed = Math.ceil(heading.prefWidth(-1)
                        + header.getInsets().getLeft() + header.getInsets().getRight()) + 1;
                column.setMaxWidth(Math.max(column.getMaxWidth(), needed));
                column.setMinWidth(Math.max(column.getMinWidth(), needed));
            }
        }
        // A new minimum widens only its own column; this lets the others give way, so that all fit the table again.
        table.getColumnResizePolicy().call(new TableView.ResizeFeatures<>(table, null, 0.0));
    }

    /** Adds or removes the muted style. Cells are reused for other rows, so the style must follow the value. */
    public static void setMuted(Cell<?> cell, boolean muted) {
        cell.getStyleClass().remove(MUTED);
        if (muted) {
            cell.getStyleClass().add(MUTED);
        }
    }

    /**
     * Shows a typed value as formatted text, for example a BigDecimal as "$1,199.99". The column keeps the typed
     * value, so sorting it compares numbers, not texts.
     */
    public static <S, T> TableCell<S, T> formatted(Function<T, String> format) {
        return new TableCell<>() {
            @Override
            protected void updateItem(T value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : format.apply(value));
            }
        };
    }

    /** A coloured badge, for example a green "Completed"; the style class gives it its colour. */
    public static <S, T> TableCell<S, T> badge(Function<T, String> text, Function<T, String> styleClass) {
        return new TableCell<>() {
            private final Label badge = new Label();

            @Override
            protected void updateItem(T value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setGraphic(null);
                    return;
                }
                badge.setText(text.apply(value));
                badge.getStyleClass().setAll("badge", styleClass.apply(value));
                setGraphic(badge);
            }
        };
    }

    /** A number of things, for example "12,500". */
    public static <S> TableCell<S, Integer> number() {
        return TableCells.<S, Integer>formatted(Format::number);
    }

    /** An amount of money, for example "$1,199.99". */
    public static <S> TableCell<S, BigDecimal> money() {
        return formatted(Format::money);
    }

    /** Optional text on one line (line breaks collapsed) with the full text in a tooltip; a muted dash if empty. */
    public static <S> TableCell<S, String> optionalText() {
        return optionalText(row -> DASH);
    }

    /**
     * Like {@link #optionalText()}, but the muted text shown for an empty value depends on the row,
     * for example "Unavailable" for an encrypted value that could not be decrypted.
     */
    public static <S> TableCell<S, String> optionalText(Function<S, String> emptyText) {
        return new OptionalTextCell<>(emptyText);
    }

    private static final class OptionalTextCell<S> extends TableCell<S, String> {
        private final Function<S, String> emptyText;
        private final Tooltip tooltip = new Tooltip();

        OptionalTextCell(Function<S, String> emptyText) {
            this.emptyText = emptyText;
            tooltip.setWrapText(true);
            tooltip.setMaxWidth(360);
        }

        @Override
        protected void updateItem(String text, boolean empty) {
            super.updateItem(text, empty);
            if (empty) {
                setMuted(this, false);
                setText(null);
                setTooltip(null);
            } else if (text == null || text.isBlank()) {
                S row = rowItem();
                setMuted(this, true);
                setText(row == null ? DASH : emptyText.apply(row));
                setTooltip(null);
            } else {
                setMuted(this, false);
                setText(text.strip().replaceAll("\\s+", " "));
                tooltip.setText(text.strip());
                setTooltip(tooltip);
            }
        }

        /** The row this cell shows, taken from the cell's own index so it always matches the value. */
        private S rowItem() {
            TableView<S> table = getTableView();
            int index = getIndex();
            return table == null || index < 0 || index >= table.getItems().size() ? null : table.getItems().get(index);
        }
    }
}
