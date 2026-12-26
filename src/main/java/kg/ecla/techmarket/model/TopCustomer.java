package kg.ecla.techmarket.model;

import java.math.BigDecimal;

/**
 * A customer ranked by the money spent on completed orders. Only the name is read: the encrypted phone and
 * address never take part in a report.
 */
public record TopCustomer(long customerId, String name, int orders, BigDecimal spent) {

    /** Only the id: the default record toString() would print the customer's name into any log or error message. */
    @Override
    public String toString() {
        return "TopCustomer[id=" + customerId + "]";
    }
}
