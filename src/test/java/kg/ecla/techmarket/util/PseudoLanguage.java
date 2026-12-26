package kg.ecla.techmarket.util;

import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.function.UnaryOperator;

/**
 * Made-up languages for tests. {@link #use} puts every English text in «»: a text that is shown without them does
 * not come from the text files, so it would stay English in every language.
 */
public final class PseudoLanguage {

    private PseudoLanguage() {
    }

    public static void use() {
        use(text -> "«" + text + "»");
    }

    /** Longer texts, as in most translations: short ones up to 80 % longer, long ones 35 %. */
    public static void useLongerTexts() {
        use(text -> {
            int length = text.length();
            int more = (int) Math.max(3, length * (length <= 10 ? 0.8 : length <= 20 ? 0.5 : 0.35));
            return text + " naero stelug parvend kimar olestra vedusa ".repeat(more / 40 + 1).substring(0, more).stripTrailing();
        });
    }

    private static void use(UnaryOperator<String> translation) {
        ResourceBundle english = english();
        Messages.use(new ResourceBundle() {
            @Override
            protected Object handleGetObject(String key) {
                return english.containsKey(key) ? translation.apply(english.getString(key)) : null;
            }

            @Override
            public Enumeration<String> getKeys() {
                return Collections.enumeration(english.keySet());
            }
        });
    }

    public static void backToEnglish() {
        Messages.use(english());
    }

    private static ResourceBundle english() {
        return ResourceBundle.getBundle("kg.ecla.techmarket.i18n.messages", Locale.ENGLISH);
    }
}
