package kg.ecla.techmarket.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Which languages there are, which of them Windows suggests, and how each counts things. */
class LanguageRulesTest {

    private final Locale windows = Locale.getDefault(Locale.Category.DISPLAY);

    @AfterEach
    void restore() {
        Locale.setDefault(Locale.Category.DISPLAY, windows);
        PseudoLanguage.backToEnglish();
    }

    @Test
    void sevenLanguagesWithTheirOwnNames() {
        assertEquals(List.of("ru Русский", "ky Кыргызча", "en English", "de Deutsch", "zh 中文", "tr Türkçe", "kk Қазақша"),
                Stream.of(Language.values()).map(l -> l.tag() + " " + l.nativeName()).toList());
    }

    @Test
    void windowsSuggestsTheLanguage() {
        assertEquals(Language.KY, suggestedBy("ky-KG"));
        assertEquals(Language.RU, suggestedBy("ru-RU"));
        assertEquals(Language.ZH, suggestedBy("zh-Hans-CN"));
        assertEquals(Language.DE, suggestedBy("de-AT"));
        assertEquals(Language.EN, suggestedBy("en-US"));
        assertEquals(Language.EN, suggestedBy("fr-FR"), "a language that the app does not speak");
    }

    private static Language suggestedBy(String tag) {
        Locale.setDefault(Locale.Category.DISPLAY, Locale.forLanguageTag(tag));
        return Language.ofSystem();
    }

    @Test
    void russianHasThreeForms() {
        assertEquals(List.of("0 заказов", "1 заказ", "2 заказа", "4 заказа", "5 заказов", "11 заказов", "12 заказов",
                        "14 заказов", "21 заказ", "22 заказа", "25 заказов", "101 заказ", "111 заказов", "112 заказов"),
                orders(Language.RU, 0, 1, 2, 4, 5, 11, 12, 14, 21, 22, 25, 101, 111, 112));
    }

    @Test
    void theOtherLanguagesHaveOneOrTwo() {
        assertEquals(List.of("0 orders", "1 order", "21 orders"), orders(Language.EN, 0, 1, 21));
        assertEquals(List.of("0 Bestellungen", "1 Bestellung", "21 Bestellungen"), orders(Language.DE, 0, 1, 21));
        assertEquals(List.of("0 个订单", "1 个订单", "21 个订单"), orders(Language.ZH, 0, 1, 21));
        assertEquals(List.of("0 sipariş", "1 sipariş", "21 sipariş"), orders(Language.TR, 0, 1, 21));
        assertEquals(List.of("0 буйрутма", "1 буйрутма", "21 буйрутма"), orders(Language.KY, 0, 1, 21));
        assertEquals(List.of("0 тапсырыс", "1 тапсырыс", "21 тапсырыс"), orders(Language.KK, 0, 1, 21));
    }

    private static List<String> orders(Language language, long... numbers) {
        Messages.use(language);
        return java.util.stream.LongStream.of(numbers).mapToObj(n -> Messages.count("count.orders", n)).toList();
    }
}
