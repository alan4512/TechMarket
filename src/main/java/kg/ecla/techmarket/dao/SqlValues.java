package kg.ecla.techmarket.dao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

/** Conversions between Java values and SQLite columns that several DAOs need. */
final class SqlValues {

    private SqlValues() {
    }

    /** Binds the value, or SQL NULL if it is null. */
    static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setLong(index, value);
        }
    }

    /**
     * Money read from a REAL column: SQLite has no DECIMAL type, and amounts are validated to 2 decimals before
     * they are stored. BigDecimal.valueOf uses the shortest decimal form of the double, so 1199.99 reads back as 1199.99.
     */
    static BigDecimal toMoney(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
