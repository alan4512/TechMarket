package kg.ecla.techmarket.util;

import java.text.MessageFormat;
import java.util.Arrays;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * The texts of the interface in the current language, read from {@code i18n/messages_<language>.properties}.
 * <p>
 * Texts are looked up at the moment they are shown, never kept in constants, so that they follow a change of
 * the language. A text without parameters is shown exactly as it is in the file; one with parameters is a
 * {@link MessageFormat} pattern.
 */
public final class Messages {

    private static final String BUNDLE = "kg.ecla.techmarket.i18n.messages";

    /** Volatile, because the services also create their messages on background threads. */
    private static volatile Language language = Language.EN;
    private static volatile ResourceBundle bundle = texts(Language.EN);

    private Messages() {
    }

    /** For the {@code %key} texts in FXML. */
    public static ResourceBundle bundle() {
        return bundle;
    }

    /** The language of the texts, dates and numbers from now on; what is on the screen already stays as it is. */
    public static void use(Language chosen) {
        bundle = texts(chosen);
        language = chosen;
    }

    public static Language language() {
        return language;
    }

    static void use(ResourceBundle texts) {
        bundle = texts;
    }

    static ResourceBundle texts(Language language) {
        return ResourceBundle.getBundle(BUNDLE, language.locale());
    }

    /** @param arguments the values for {0}, {1} ...; numbers are shown as they are, without grouping */
    public static String get(String key, Object... arguments) {
        String text = bundle.getString(key);
        if (arguments.length == 0) {
            return text;
        }
        return new MessageFormat(text, Locale.ROOT).format(Arrays.stream(arguments).map(String::valueOf).toArray());
    }

    /**
     * A text about a number of things, which has one form for each grammatical number: {@code key.one} for
     * "1 order" and {@code key.other} for "5 orders". Other languages have other forms, see
     * {@link Language#pluralForm}.
     *
     * @param number the value for {0}, shown like all numbers of things: "12,500 orders"
     * @param more   the values for {1}, {2} ...
     */
    public static String count(String key, long number, Object... more) {
        Object[] arguments = new Object[more.length + 1];
        arguments[0] = Format.number(number);
        System.arraycopy(more, 0, arguments, 1, more.length);
        return get(key + "." + language.pluralForm(number), arguments);
    }
}
