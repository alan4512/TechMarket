package kg.ecla.techmarket.service;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderDetails;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.util.Format;
import kg.ecla.techmarket.util.Messages;

/**
 * Order rules:
 * <ul>
 *   <li>an order has an existing customer and at least one product, each product on one line only;</li>
 *   <li>a quantity is a whole number from 1 to the product's stock;</li>
 *   <li>a line's price is the product's price when the order is created. It is stored with the line, so later
 *       price changes never change an existing order;</li>
 *   <li>creating an order takes its products out of stock; cancelling it puts them back, once.</li>
 * </ul>
 * The input is checked here. Stock, prices and existence can change at any moment (in another window of the
 * app), so {@link OrderDao} checks them again inside the transaction that saves the order. Messages never
 * contain a customer's phone or address.
 */
public class OrderService {

    public static final String CUSTOMER = "customer";
    public static final String PRODUCT = "product";
    public static final String QUANTITY = "quantity";
    /** Key of the messages about the order's lines as a whole. */
    public static final String ITEMS = "items";

    /** Key of the message. */
    static final String NO_LONGER_EXISTS = "order.gone";
    /** "12" or "#12"; at most 18 digits, so that it always fits in a long. */
    private static final Pattern ORDER_NUMBER = Pattern.compile("#?(\\d{1,18})");

    private final OrderDao dao;
    private final CustomerDao customers;

    /** @param customers reads an order's customer, decrypting the phone and address with the session key */
    public OrderService(OrderDao dao, CustomerDao customers) {
        this.dao = dao;
        this.customers = customers;
    }

    /**
     * Orders whose customer name contains {@code query}, or whose number is {@code query} ("12" or "#12"),
     * newest first. A blank query means all orders; {@code status == null} means any status.
     */
    public List<Order> search(String query, OrderStatus status) {
        String text = query == null ? "" : query.strip();
        Matcher number = ORDER_NUMBER.matcher(text);
        Long orderId = number.matches() ? Long.valueOf(number.group(1)) : null;
        return dao.search(text, orderId, status);
    }

    /**
     * Checks a line before it is added to a new order and returns it with the product's current price.
     * Stock and price are those of {@code product} as the order window loaded it; {@link #create} checks them
     * again when the order is saved.
     *
     * @param itemsSoFar the lines already in the order
     * @throws ValidationException with a message for the product or the quantity
     */
    public OrderItem newItem(Product product, String quantityText, List<OrderItem> itemsSoFar) throws ValidationException {
        Map<String, String> errors = new LinkedHashMap<>();
        Integer quantity = ProductService.parseCount(quantityText, QUANTITY, "product.quantity", errors);
        if (quantity != null && quantity == 0) {
            errors.put(QUANTITY, Messages.get("order.quantity.tooLow"));
            quantity = null;
        }
        if (product == null) {
            errors.put(PRODUCT, Messages.get("order.product.required"));
        } else if (itemsSoFar.stream().anyMatch(item -> item.productId() == product.id())) {
            errors.put(PRODUCT, Messages.get("order.product.duplicate"));
        } else if (product.quantity() == 0) {
            errors.put(PRODUCT, Messages.get("order.product.outOfStock"));
        } else if (quantity != null && quantity > product.quantity()) {
            errors.put(QUANTITY, Messages.get("order.quantity.notInStock", product.quantity()));
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        return new OrderItem(product.id(), product.name(), quantity, product.price());
    }

    /**
     * Validates and saves a new order, and takes its products out of stock, in one transaction.
     *
     * @param items one line per product, with the prices shown to the user
     * @return the order as stored
     * @throws ValidationException with a message for the customer or the lines; then nothing was saved
     */
    public Order create(Long customerId, List<OrderItem> items) throws ValidationException {
        Map<String, String> errors = new LinkedHashMap<>();
        if (customerId == null) {
            errors.put(CUSTOMER, Messages.get("order.customer.required"));
        }
        String itemsProblem = checkItems(items);
        if (itemsProblem != null) {
            errors.put(ITEMS, itemsProblem);
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        long id;
        try {
            id = dao.create(customerId, List.copyOf(items), LocalDate.now().toString());
        } catch (OrderDao.CustomerNotFoundException e) {
            throw new ValidationException(Map.of(CUSTOMER, Messages.get("order.customer.gone")));
        } catch (OrderDao.ProductNotFoundException e) {
            throw new ValidationException(Map.of(ITEMS,
                    Messages.get("order.item.gone", e.item().productName())));
        } catch (OrderDao.PriceChangedException e) {
            throw new ValidationException(Map.of(ITEMS, Messages.get("order.item.priceChanged",
                    e.item().productName(), Format.money(e.item().unitPrice()), Format.money(e.currentPrice()))));
        } catch (OrderDao.InsufficientStockException e) {
            throw new ValidationException(Map.of(ITEMS, stockMessage(e.item(), e.available())));
        }
        return dao.findById(id).orElseThrow(() -> new ValidationException(Messages.get(NO_LONGER_EXISTS)));
    }

    /**
     * Cancels the order and puts its products back into stock, in one transaction.
     *
     * @return the order as stored afterwards
     * @throws ValidationException if it is already cancelled or no longer exists; then nothing changed
     */
    public Order cancel(long orderId) throws ValidationException {
        try {
            dao.cancel(orderId);
        } catch (OrderDao.AlreadyCancelledException e) {
            throw new ValidationException(Messages.get("order.alreadyCancelled", orderId));
        } catch (OrderDao.OrderNotFoundException e) {
            throw new ValidationException(Messages.get(NO_LONGER_EXISTS));
        } catch (OrderDao.ProductNotFoundException e) {
            throw new ValidationException(Messages.get("order.cancelProductGone", orderId));
        }
        return dao.findById(orderId).orElseThrow(() -> new ValidationException(Messages.get(NO_LONGER_EXISTS)));
    }

    /**
     * The order with its lines (the prices stored in the order) and its customer, whose phone and address are
     * decrypted with the signed-in user's key.
     *
     * @throws ValidationException if the order no longer exists
     */
    public OrderDetails details(long orderId) throws ValidationException {
        Order order = dao.findById(orderId).orElseThrow(() -> new ValidationException(Messages.get(NO_LONGER_EXISTS)));
        Customer customer = customers.findById(order.customerId())
                .orElseThrow(() -> new ValidationException(Messages.get(NO_LONGER_EXISTS)));
        return new OrderDetails(order, customer, dao.findItems(orderId));
    }

    /** @return what is wrong with the lines, or null if nothing */
    private static String checkItems(List<OrderItem> items) {
        if (items == null || items.isEmpty()) {
            return Messages.get("order.items.required");
        }
        Set<Long> products = new HashSet<>();
        for (OrderItem item : items) {
            if (item == null || item.productName() == null || item.unitPrice() == null
                    || item.unitPrice().signum() < 0) {
                return Messages.get("order.items.invalid");
            }
            if (item.quantity() < 1) {
                return Messages.get("order.item.quantityTooLow", item.productName());
            }
            if (item.quantity() > ProductService.MAX_COUNT.intValue()) {
                return Messages.get("order.item.quantityTooHigh", item.productName());
            }
            if (!products.add(item.productId())) {
                return Messages.get("order.item.duplicate", item.productName());
            }
        }
        return null;
    }

    private static String stockMessage(OrderItem item, int available) {
        if (available == 0) {
            return Messages.get("order.item.outOfStock", item.productName());
        }
        return Messages.get("order.item.notEnough", item.productName(), available, item.quantity());
    }
}
