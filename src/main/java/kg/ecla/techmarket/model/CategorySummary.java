package kg.ecla.techmarket.model;

/** One row of the Categories screen: a category and how many products it currently holds. */
public record CategorySummary(Category category, int productCount) {
}
