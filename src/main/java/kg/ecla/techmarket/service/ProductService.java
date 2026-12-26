package kg.ecla.techmarket.service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.util.Messages;

/** Product rules: validation of the form input, create/update/delete and search. */
public class ProductService {

    public static final String NAME = "name";
    public static final String CATEGORY = "category";
    public static final String PRICE = "price";
    public static final String QUANTITY = "quantity";
    public static final String MIN_STOCK = "minStock";
    /** The explanation of {@link StockChangedException}: it has no field of its own, so the form shows it on top. */
    public static final String STOCK_CHANGED = "stockChanged";

    public static final int DEFAULT_MIN_STOCK = 5;
    static final int MAX_NAME_LENGTH = 100;
    static final BigDecimal MAX_PRICE = new BigDecimal("1000000");
    static final BigInteger MAX_COUNT = BigInteger.valueOf(1_000_000);
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+(\\.\\d+)?");
    private static final Pattern INTEGER = Pattern.compile("-?\\d+");
    /** Key of the message. */
    private static final String NO_LONGER_EXISTS = "product.gone";

    private final ProductDao dao;

    public ProductService(ProductDao dao) {
        this.dao = dao;
    }

    /** @param categoryId null for all categories */
    public List<Product> search(String nameQuery, Long categoryId) {
        return dao.search(nameQuery, categoryId);
    }

    /**
     * The product as it is now in the database, for example for the edit form.
     *
     * @throws ValidationException if it no longer exists
     */
    public Product find(long id) throws ValidationException {
        return dao.findById(id).orElseThrow(() -> new ValidationException(Messages.get(NO_LONGER_EXISTS)));
    }

    /**
     * Validates the form input and inserts a new product, or updates the product the edit form was opened for.
     *
     * @param loaded the product as the edit form loaded it, or null to add a new product. Its quantity is the
     *               stock the user saw: the update is saved only if the stock is still the same
     * @return the saved product as stored in the database (with its category name)
     * @throws StockChangedException if the stock changed after the form loaded the product; nothing was saved
     * @throws ValidationException   with one message per invalid field, or a general message
     */
    public Product save(Product loaded, ProductInput input) throws ValidationException {
        Long id = loaded == null ? null : loaded.id();
        Map<String, String> errors = new LinkedHashMap<>();
        String name = validateName(input.name(), id, errors);
        if (input.categoryId() == null) {
            errors.put(CATEGORY, Messages.get("product.category.required"));
        }
        BigDecimal price = parsePrice(input.price(), errors);
        Integer quantity = parseCount(input.quantity(), QUANTITY, "product.quantity", errors);
        Integer minStock = parseCount(input.minStock(), MIN_STOCK, "product.minStock", errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Product product = new Product(id == null ? 0 : id, name, input.categoryId(), null, price,
                quantity, minStock, LocalDate.now().toString());
        try {
            long savedId = id == null ? dao.insert(product) : updateExisting(product, loaded.quantity());
            return dao.findById(savedId).orElseThrow(() -> new ValidationException(Messages.get(NO_LONGER_EXISTS)));
        } catch (ConstraintViolationException e) {
            if (e.type() == ConstraintViolationException.Type.FOREIGN_KEY) {
                throw new ValidationException(Map.of(CATEGORY, Messages.get("product.category.gone")));
            }
            throw e;
        }
    }

    /** @throws ValidationException if the product is part of an order (protected by a foreign key) */
    public void delete(long id) throws ValidationException {
        try {
            dao.delete(id);
        } catch (ConstraintViolationException e) {
            if (e.type() == ConstraintViolationException.Type.FOREIGN_KEY) {
                throw new ValidationException(Messages.get("product.inUse"));
            }
            throw e;
        }
    }

    private long updateExisting(Product product, int loadedQuantity) throws ValidationException {
        try {
            if (!dao.update(product, loadedQuantity)) {
                throw new ValidationException(Messages.get(NO_LONGER_EXISTS));
            }
        } catch (ProductDao.StockChangedException e) {
            throw stockChanged(e, product.quantity());
        }
        return product.id();
    }

    /** @param entered the quantity the user saved, which was not written */
    private static StockChangedException stockChanged(ProductDao.StockChangedException e, int entered) {
        int was = e.loadedQuantity();
        int now = e.current().quantity();
        String explanation = entered == was
                ? Messages.get("product.stockChanged.quantityKept", was, now)
                : Messages.get("product.stockChanged.quantityEntered", was, now, entered);
        return new StockChangedException(Map.of(STOCK_CHANGED, explanation,
                QUANTITY, Messages.get("product.quantity.changed", was, now)), e.current());
    }

    private String validateName(String raw, Long id, Map<String, String> errors) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            errors.put(NAME, Messages.get("product.name.required"));
        } else if (name.length() < 2) {
            errors.put(NAME, Messages.get("name.tooShort"));
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.put(NAME, Messages.get("name.tooLong", MAX_NAME_LENGTH));
        } else if (dao.existsByName(name, id == null ? 0 : id)) {
            errors.put(NAME, Messages.get("product.name.taken"));
        }
        return name;
    }

    /** Accepts "1199.99" and "1199,99". Must be greater than 0, at most 1,000,000, with at most 2 decimals. */
    static BigDecimal parsePrice(String raw, Map<String, String> errors) {
        String text = raw == null ? "" : raw.trim().replace(',', '.');
        String problem = null;
        BigDecimal price = null;
        if (text.isEmpty()) {
            problem = Messages.get("product.price.required");
        } else if (!DECIMAL.matcher(text).matches()) {
            problem = Messages.get("product.price.notNumber");
        } else {
            price = new BigDecimal(text);
            if (price.signum() <= 0) {
                problem = Messages.get("product.price.notPositive");
            } else if (price.stripTrailingZeros().scale() > 2) {
                problem = Messages.get("product.price.tooPrecise");
            } else if (price.compareTo(MAX_PRICE) > 0) {
                problem = Messages.get("product.price.tooHigh");
            }
        }
        if (problem != null) {
            errors.put(PRICE, problem);
            return null;
        }
        return price.setScale(2);
    }

    /**
     * A whole number from 0 to 1,000,000; BigInteger avoids overflow on very long input.
     *
     * @param messages start of the keys of the messages, which exist for each field: in most languages the
     *                 rest of the sentence depends on the name of the field
     */
    static Integer parseCount(String raw, String field, String messages, Map<String, String> errors) {
        String text = raw == null ? "" : raw.trim();
        String problem = null;
        if (text.isEmpty()) {
            problem = Messages.get(messages + ".required");
        } else if (!INTEGER.matcher(text).matches()) {
            problem = Messages.get(messages + ".notWhole");
        } else {
            BigInteger value = new BigInteger(text);
            if (value.signum() < 0) {
                problem = Messages.get(messages + ".negative");
            } else if (value.compareTo(MAX_COUNT) > 0) {
                problem = Messages.get(messages + ".tooHigh");
            } else {
                return value.intValue();
            }
        }
        errors.put(field, problem);
        return null;
    }

    /**
     * The stock changed after the edit form loaded the product, for example because of an order; nothing was
     * saved. The messages explain it, and {@link #current()} lets the form show the current stock.
     */
    public static final class StockChangedException extends ValidationException {
        private final Product current;

        StockChangedException(Map<String, String> fieldErrors, Product current) {
            super(fieldErrors);
            this.current = current;
        }

        /** The product as it is now in the database; its quantity is the stock to compare the next save with. */
        public Product current() {
            return current;
        }
    }
}
