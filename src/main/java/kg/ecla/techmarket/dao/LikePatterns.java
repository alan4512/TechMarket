package kg.ecla.techmarket.dao;

import java.util.Locale;

/**
 * LIKE patterns for the name searches of the DAOs. They are used as
 * {@code unicode_lower(column) LIKE ? ESCAPE '\'}: the pattern is lower-cased the same way, and
 * '%', '_' and '\' typed by the user are matched literally instead of acting as wildcards.
 */
final class LikePatterns {

    private LikePatterns() {
    }

    /** "Contains" pattern for the query; a blank query matches every row. */
    static String contains(String query) {
        String text = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
