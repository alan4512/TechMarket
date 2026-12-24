package kg.ecla.techmarket.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;

import org.sqlite.Function;

/**
 * Custom SQL functions registered on every connection.
 * SQLite's built-in lower(), LIKE and COLLATE NOCASE only fold ASCII letters, so "Ноутбук" and
 * "ноутбук" would be different. unicode_lower() uses Java's Unicode-aware lower-casing instead,
 * which makes search and duplicate-name checks case-insensitive for every alphabet.
 */
final class SqlFunctions {

    static final String UNICODE_LOWER = "unicode_lower";

    private SqlFunctions() {
    }

    static void register(Connection connection) throws SQLException {
        Function.create(connection, UNICODE_LOWER, new UnicodeLower(), 1, Function.FLAG_DETERMINISTIC);
    }

    private static final class UnicodeLower extends Function {
        @Override
        protected void xFunc() throws SQLException {
            String value = value_text(0);
            if (value == null) {
                result();
            } else {
                result(value.toLowerCase(Locale.ROOT));
            }
        }
    }
}
