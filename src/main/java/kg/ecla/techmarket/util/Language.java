package kg.ecla.techmarket.util;

import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** The languages of the interface, in the order in which they are offered. */
public enum Language {

    RU("ru", "Русский"),
    KY("ky", "Кыргызча"),
    EN("en", "English"),
    DE("de", "Deutsch"),
    ZH("zh", "中文"),
    TR("tr", "Türkçe"),
    KK("kk", "Қазақша");

    private final Locale locale;
    private final String nativeName;

    Language(String tag, String nativeName) {
        this.locale = Locale.of(tag);
        this.nativeName = nativeName;
    }

    /** The language with this tag, for example "ru"; empty if the app does not speak it. */
    public static Optional<Language> of(String tag) {
        return Stream.of(values()).filter(language -> language.tag().equals(tag)).findFirst();
    }

    /** The language of Windows, or English if the app does not speak it. */
    public static Language ofSystem() {
        return of(Locale.getDefault(Locale.Category.DISPLAY).getLanguage()).orElse(EN);
    }

    public String tag() {
        return locale.getLanguage();
    }

    /** Decides how dates and numbers are written. */
    public Locale locale() {
        return locale;
    }

    /** The name in the language itself, so that everybody finds their own. */
    public String nativeName() {
        return nativeName;
    }

    /**
     * Which form of a word goes with a number: "one" order, "other" orders; in Russian "one" заказ (1, 21),
     * "few" заказа (2, 24), "many" заказов (5, 11). These are the plural categories of Unicode CLDR.
     */
    public String pluralForm(long number) {
        return switch (this) {
            case RU -> {
                long tens = number % 100;
                long ones = number % 10;
                if (tens >= 11 && tens <= 14) {
                    yield "many";
                }
                yield ones == 1 ? "one" : ones >= 2 && ones <= 4 ? "few" : "many";
            }
            case ZH -> "other";
            default -> number == 1 ? "one" : "other";
        };
    }
}
