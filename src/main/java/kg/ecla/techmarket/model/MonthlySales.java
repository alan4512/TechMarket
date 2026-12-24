package kg.ecla.techmarket.model;

/** Revenue of one month; {@code month} is formatted YYYY-MM. */
public record MonthlySales(String month, double revenue) {
}
