package kg.ecla.techmarket.util;

import java.util.function.Function;

import javafx.util.StringConverter;

/** StringConverters for ComboBoxes that only display values (the user never types into them). */
public final class Converters {

    private Converters() {
    }

    public static <T> StringConverter<T> displayText(Function<T, String> text) {
        return new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : text.apply(item);
            }

            @Override
            public T fromString(String string) {
                throw new UnsupportedOperationException("Display-only converter");
            }
        };
    }
}
