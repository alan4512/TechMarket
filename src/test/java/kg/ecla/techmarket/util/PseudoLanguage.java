package kg.ecla.techmarket.util;

import java.util.Collections;
import java.util.Enumeration;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * A made-up language for tests: every English text in «». A text that is shown without them does not come from
 * the text files, so it would stay English in every language.
 */
public final class PseudoLanguage {

    private PseudoLanguage() {
    }

    public static void use() {
        ResourceBundle english = english();
        Messages.use(new ResourceBundle() {
            @Override
            protected Object handleGetObject(String key) {
                return english.containsKey(key) ? "«" + english.getString(key) + "»" : null;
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
