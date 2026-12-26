package kg.ecla.techmarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.db.DataAccessException;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;
import kg.ecla.techmarket.model.Order;
import kg.ecla.techmarket.model.OrderDetails;
import kg.ecla.techmarket.model.OrderItem;
import kg.ecla.techmarket.model.OrderStatus;
import kg.ecla.techmarket.model.Product;
import kg.ecla.techmarket.model.ProductInput;
import kg.ecla.techmarket.security.PasswordUtil;
import kg.ecla.techmarket.util.Messages;

/** The order rules, on a temporary database with real DAOs. */
class OrderServiceTest {

    private static final int THREADS = 8;

    @TempDir Path tempDir;
    private Database database;
    /** Stands in for the key that Session holds after a login. */
    private final byte[] key = PasswordUtil.pbkdf2("password1".toCharArray(), PasswordUtil.newSalt(), 1000);
    private OrderService orders;
    private ProductService products;
    private CustomerService customers;
    private ExecutorService pool;
    private Category electronics;
    private Product laptop;
    private Product mouse;
    private Product cable;
    private Customer aigul;
    private Customer bakyt;

    @BeforeEach
    void setUp() throws ValidationException {
        database = new Database(tempDir.resolve("orders.db"));
        database.initSchema();
        pool = Executors.newFixedThreadPool(THREADS);
        CustomerDao customerDao = new CustomerDao(database, () -> key);
        customers = new CustomerService(customerDao);
        products = new ProductService(new ProductDao(database));
        orders = new OrderService(new OrderDao(database), customerDao);
        electronics = new CategoryService(new CategoryDao(database)).create("Electronics", null);
        laptop = products.save(null, new ProductInput("Laptop", electronics.id(), "1199.99", "5", "2"));
        mouse = products.save(null, new ProductInput("Mouse", electronics.id(), "25.50", "10", "2"));
        cable = products.save(null, new ProductInput("Cable", electronics.id(), "9.99", "0", "2"));
        aigul = customers.save(null, new CustomerInput("Айгуль Бекова", "+996 555 123 456", "aigul@example.com",
                "Бишкек, ул. Киевская 1"));
        bakyt = customers.save(null, new CustomerInput("Bakyt Asanov", "0700 111 222", null, null));
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
    }

    /** Lines made the way the order window makes them: product, quantity, product, quantity, ... */
    private List<OrderItem> lines(Object... productsAndQuantities) throws ValidationException {
        List<OrderItem> items = new ArrayList<>();
        for (int i = 0; i < productsAndQuantities.length; i += 2) {
            items.add(orders.newItem((Product) productsAndQuantities[i], String.valueOf(productsAndQuantities[i + 1]),
                    items));
        }
        return items;
    }

    private int stock(Product product) {
        return products.search("", null).stream().filter(p -> p.id() == product.id()).findFirst().orElseThrow()
                .quantity();
    }

    private Map<String, String> lineErrors(Product product, String quantity, List<OrderItem> itemsSoFar) {
        return assertThrows(ValidationException.class, () -> orders.newItem(product, quantity, itemsSoFar)).fieldErrors();
    }

    private Map<String, String> createErrors(Long customerId, List<OrderItem> items) {
        return assertThrows(ValidationException.class, () -> orders.create(customerId, items)).fieldErrors();
    }

    private int orderCount() throws SQLException {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM orders");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : -1;
        }
    }

    private void assertNothingWasSaved() throws SQLException {
        assertEquals(0, orderCount(), "no order was saved");
        assertEquals(5, stock(laptop));
        assertEquals(10, stock(mouse));
        assertEquals(0, stock(cable));
    }

    @Test
    void aValidOrderWithSeveralProductsIsSavedWithTheCorrectTotal() throws Exception {
        List<OrderItem> items = lines(laptop, 2, mouse, 3);
        assertEquals(List.of(new OrderItem(laptop.id(), "Laptop", 2, new BigDecimal("1199.99")),
                new OrderItem(mouse.id(), "Mouse", 3, new BigDecimal("25.50"))), items, "the current prices");
        assertEquals(new BigDecimal("2399.98"), items.get(0).subtotal());
        assertEquals(new BigDecimal("76.50"), items.get(1).subtotal());
        assertEquals(new BigDecimal("2476.48"), OrderItem.totalOf(items));

        Order order = orders.create(aigul.id(), items);
        assertTrue(order.id() > 0);
        assertEquals(aigul.id(), order.customerId());
        assertEquals("Айгуль Бекова", order.customerName());
        assertEquals(LocalDate.now().toString(), order.orderDate());
        assertEquals(new BigDecimal("2476.48"), order.total());
        assertEquals(OrderStatus.COMPLETED, order.status());
        assertEquals(5, order.itemCount());
        assertEquals(List.of(order), orders.search("", null));
        assertEquals(items, orders.details(order.id()).items());
    }

    @Test
    void theOrderedQuantitiesAreTakenOutOfStock() throws Exception {
        orders.create(aigul.id(), lines(laptop, 2, mouse, 3));
        assertEquals(3, stock(laptop));
        assertEquals(7, stock(mouse));
        orders.create(bakyt.id(), lines(laptop, 3));
        assertEquals(0, stock(laptop), "the last units can be sold");
        assertEquals(Map.of(OrderService.PRODUCT, "This product is out of stock"),
                lineErrors(products.search("Laptop", null).get(0), "1", List.of()));
    }

    @Test
    void notEnoughStockIsRefusedAndNothingChanges() throws Exception {
        assertEquals(Map.of(OrderService.QUANTITY, "Only 5 in stock"), lineErrors(laptop, "6", List.of()));
        assertEquals(Map.of(OrderService.PRODUCT, "This product is out of stock"), lineErrors(cable, "1", List.of()));

        // Lines made while there was enough stock; then another window sells 4 laptops.
        List<OrderItem> items = lines(mouse, 1, laptop, 2);
        Order other = orders.create(bakyt.id(), lines(laptop, 4));
        assertEquals(Map.of(OrderService.ITEMS, "Not enough stock for \"Laptop\": 1 available, 2 in the order."),
                createErrors(aigul.id(), items));
        assertEquals(1, stock(laptop));
        assertEquals(10, stock(mouse), "the mouse line was not saved on its own");
        assertEquals(List.of(other), orders.search("", null));

        List<OrderItem> outOfStock = List.of(new OrderItem(cable.id(), "Cable", 1, new BigDecimal("9.99")));
        assertEquals(Map.of(OrderService.ITEMS, "\"Cable\" is out of stock. Remove it from the order."),
                createErrors(aigul.id(), outOfStock));
        assertEquals(1, orderCount());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "''      | Quantity is required",
            "abc     | Quantity must be a whole number",
            "1.5     | Quantity must be a whole number",
            "0       | Quantity must be at least 1",
            "-1      | Quantity cannot be negative",
            "1000001 | Quantity cannot exceed 1,000,000",
            "6       | Only 5 in stock"})
    void invalidQuantitiesAreRefusedWhenALineIsAdded(String quantity, String message) {
        assertEquals(Map.of(OrderService.QUANTITY, message), lineErrors(laptop, quantity, List.of()));
    }

    @Test
    void invalidQuantitiesAreRefusedWhenTheOrderIsSaved() throws Exception {
        for (int quantity : new int[] {0, -2}) {
            List<OrderItem> items = List.of(new OrderItem(laptop.id(), "Laptop", quantity, laptop.price()));
            assertEquals(Map.of(OrderService.ITEMS, "The quantity of \"Laptop\" must be at least 1"),
                    createErrors(aigul.id(), items));
        }
        List<OrderItem> tooMany = List.of(new OrderItem(laptop.id(), "Laptop", 1_000_001, laptop.price()));
        assertEquals(Map.of(OrderService.ITEMS, "The quantity of \"Laptop\" cannot exceed 1,000,000"),
                createErrors(aigul.id(), tooMany));
        assertNothingWasSaved();
    }

    @Test
    void anEmptyOrderIsRefused() throws Exception {
        assertEquals(Map.of(OrderService.ITEMS, "Add at least one product to the order"),
                createErrors(aigul.id(), List.of()));
        assertEquals(Map.of(OrderService.ITEMS, "Add at least one product to the order"), createErrors(aigul.id(), null));
        assertEquals(Map.of(OrderService.CUSTOMER, "Choose a customer",
                OrderService.ITEMS, "Add at least one product to the order"), createErrors(null, List.of()));
        assertNothingWasSaved();
    }

    @Test
    void duplicateProductsAreRefused() throws Exception {
        List<OrderItem> items = lines(laptop, 1);
        assertEquals(Map.of(OrderService.PRODUCT,
                "This product is already in the order. Remove its line to change the quantity."),
                lineErrors(laptop, "2", items));

        List<OrderItem> twice = List.of(items.get(0), new OrderItem(laptop.id(), "Laptop", 2, laptop.price()));
        assertEquals(Map.of(OrderService.ITEMS, "\"Laptop\" is in the order more than once. Use one line per product."),
                createErrors(aigul.id(), twice));
        assertNothingWasSaved();
    }

    @Test
    void anInvalidCustomerIsRefused() throws Exception {
        List<OrderItem> items = lines(laptop, 1);
        assertEquals(Map.of(OrderService.CUSTOMER, "Choose a customer"), createErrors(null, items));
        assertEquals(Map.of(OrderService.CUSTOMER, "This customer no longer exists. Choose another customer."),
                createErrors(999L, items));
        customers.delete(bakyt.id()); // for example deleted in another window while the order was being made
        assertEquals(Map.of(OrderService.CUSTOMER, "This customer no longer exists. Choose another customer."),
                createErrors(bakyt.id(), items));
        assertNothingWasSaved();
    }

    @Test
    void anInvalidProductIsRefused() throws Exception {
        assertEquals(Map.of(OrderService.PRODUCT, "Choose a product"), lineErrors(null, "1", List.of()));

        List<OrderItem> ghost = List.of(new OrderItem(999, "Ghost", 1, new BigDecimal("1.00")));
        assertEquals(Map.of(OrderService.ITEMS, "\"Ghost\" no longer exists. Remove it from the order."),
                createErrors(aigul.id(), ghost));

        List<OrderItem> items = lines(laptop, 1, mouse, 1);
        products.delete(mouse.id()); // deleted in another window after it was added to the order
        assertEquals(Map.of(OrderService.ITEMS, "\"Mouse\" no longer exists. Remove it from the order."),
                createErrors(aigul.id(), items));
        assertEquals(0, orderCount());
        assertEquals(5, stock(laptop));

        List<OrderItem> invalid = new ArrayList<>(lines(laptop, 1));
        invalid.add(null);
        assertEquals(Map.of(OrderService.ITEMS, "The order contains an invalid line. Remove it and add the product again."),
                createErrors(aigul.id(), invalid));
    }

    @Test
    void cancellingAnOrderReturnsItsProductsToStock() throws Exception {
        Order order = orders.create(aigul.id(), lines(laptop, 2, mouse, 3));
        Order cancelled = orders.cancel(order.id());
        assertEquals(OrderStatus.CANCELLED, cancelled.status());
        assertEquals(order.total(), cancelled.total(), "the total is kept for the history");
        assertEquals(5, stock(laptop));
        assertEquals(10, stock(mouse));
        assertEquals(List.of(cancelled), orders.search("", OrderStatus.CANCELLED));
        assertEquals(List.of(), orders.search("", OrderStatus.COMPLETED));
    }

    @Test
    void cancellingTwiceDoesNotReturnTheStockTwice() throws Exception {
        Order order = orders.create(aigul.id(), lines(laptop, 2, mouse, 3));
        orders.cancel(order.id());
        ValidationException e = assertThrows(ValidationException.class, () -> orders.cancel(order.id()));
        assertEquals("Order #" + order.id() + " is already cancelled. "
                + "Its products were returned to stock when it was cancelled.", e.getMessage());
        assertEquals(5, stock(laptop), "not 7");
        assertEquals(10, stock(mouse), "not 13");

        assertEquals(Messages.get(OrderService.NO_LONGER_EXISTS),
                assertThrows(ValidationException.class, () -> orders.cancel(999)).getMessage());
    }

    @Test
    void laterPriceChangesDoNotChangeExistingOrders() throws Exception {
        Order old = orders.create(aigul.id(), lines(laptop, 2));
        Product cheaper = products.save(products.find(laptop.id()),
                new ProductInput("Laptop", electronics.id(), "999", "3", "2"));
        assertEquals(new BigDecimal("999.00"), cheaper.price());

        assertEquals(new BigDecimal("2399.98"), orders.search("#" + old.id(), null).get(0).total());
        OrderDetails details = orders.details(old.id());
        assertEquals(new BigDecimal("1199.99"), details.items().get(0).unitPrice());
        assertEquals(new BigDecimal("2399.98"), details.items().get(0).subtotal());

        Order newer = orders.create(bakyt.id(), lines(cheaper, 1));
        assertEquals(new BigDecimal("999.00"), newer.total(), "a new order uses the new price");

        orders.cancel(old.id());
        assertEquals(new BigDecimal("2399.98"), orders.details(old.id()).order().total());
        assertEquals(new BigDecimal("1199.99"), orders.details(old.id()).items().get(0).unitPrice());
    }

    @Test
    void aPriceChangedWhileTheOrderWasBeingMadeIsRefused() throws Exception {
        List<OrderItem> items = lines(laptop, 1); // the window showed $1,199.99
        products.save(products.find(laptop.id()), new ProductInput("Laptop", electronics.id(), "1099", "5", "2"));
        assertEquals(Map.of(OrderService.ITEMS, "The price of \"Laptop\" has changed from $1,199.99 to $1,099.00. "
                + "Check the order and save it again."), createErrors(aigul.id(), items));
        assertNothingWasSaved();
    }

    @Test
    void theStockUpdateRefusesEvenWhenEveryEarlierCheckWasPassed() throws Exception {
        List<OrderItem> items = lines(laptop, 3); // the service's check: 3 of 5, accepted
        // After every check, a test trigger takes the stock down to 1 as soon as the line is written; only the
        // condition of the stock UPDATE is left to refuse.
        try (Connection c = database.getConnection(); PreparedStatement ps = c.prepareStatement(
                "CREATE TRIGGER test_stock_gone AFTER INSERT ON order_items "
                        + "BEGIN UPDATE products SET quantity = 1 WHERE id = NEW.product_id; END")) {
            ps.execute();
        }
        assertEquals(Map.of(OrderService.ITEMS, "Not enough stock for \"Laptop\": 1 available, 3 in the order."),
                createErrors(aigul.id(), items));
        assertNothingWasSaved();
    }

    @Test
    void ordersAtTheSameMomentNeverSellMoreThanTheStock() throws Exception {
        // 8 windows of the app order 2 laptops each at the same moment; there are 5.
        CyclicBarrier start = new CyclicBarrier(THREADS);
        List<Future<String>> futures = new ArrayList<>();
        List<OrderItem> twoLaptops = lines(laptop, 2);
        for (int i = 0; i < THREADS; i++) {
            futures.add(pool.submit(() -> {
                Database own = new Database(database.file());
                CustomerDao ownCustomers = new CustomerDao(own, () -> key);
                OrderService window = new OrderService(new OrderDao(own), ownCustomers);
                start.await(10, TimeUnit.SECONDS);
                try {
                    window.create(aigul.id(), twoLaptops);
                    return "created";
                } catch (ValidationException e) {
                    return e.fieldErrors().get(OrderService.ITEMS);
                } catch (RuntimeException e) {
                    return "error: " + e;
                }
            }));
        }
        List<String> outcomes = new ArrayList<>();
        for (Future<String> future : futures) {
            outcomes.add(future.get(30, TimeUnit.SECONDS));
        }
        assertEquals(2, outcomes.stream().filter("created"::equals).count(), outcomes.toString());
        assertEquals(THREADS - 2, outcomes.stream()
                .filter("Not enough stock for \"Laptop\": 1 available, 2 in the order."::equals).count(),
                outcomes.toString());
        assertEquals(1, stock(laptop), "5 - 2 - 2, never negative");
        assertEquals(2, orderCount());
        assertEquals(4, orders.search("", null).stream().mapToInt(Order::itemCount).sum());
    }

    @Test
    void searchFindsOrdersByNumberOrCustomerNameAndFiltersByStatus() throws Exception {
        Order first = orders.create(aigul.id(), lines(mouse, 1));
        Order second = orders.create(bakyt.id(), lines(mouse, 2));
        orders.cancel(first.id());
        Order firstNow = orders.search("#" + first.id(), null).get(0);

        assertEquals(List.of(second, firstNow), orders.search("", null));
        assertEquals(List.of(second, firstNow), orders.search(null, null));
        assertEquals(List.of(second), orders.search(" #" + second.id() + " ", null));
        assertEquals(List.of(second), orders.search(String.valueOf(second.id()), null));
        assertEquals(List.of(firstNow), orders.search("бекова", null));
        assertEquals(List.of(), orders.search("бекова", OrderStatus.COMPLETED));
        assertEquals(List.of(), orders.search("#", null));
        assertEquals(List.of(), orders.search("99999999999999999999", null), "too long for a number: searched as a name");
    }

    @Test
    void detailsShowTheDecryptedContactAndTheStoredLines() throws Exception {
        Order order = orders.create(aigul.id(), lines(laptop, 2, mouse, 3));
        OrderDetails details = orders.details(order.id());
        assertEquals(order, details.order());
        assertEquals(aigul, details.customer(), "phone and address decrypted with the session key");
        assertEquals("+996 555 123 456", details.customer().phone());
        assertEquals(lines(laptop, 2, mouse, 3), details.items());
        assertEquals(Messages.get(OrderService.NO_LONGER_EXISTS),
                assertThrows(ValidationException.class, () -> orders.details(999)).getMessage());
    }

    @Test
    void withoutASignedInUserOrdersAreListedButNoContactDataIsRead() throws Exception {
        Order order = orders.create(aigul.id(), lines(laptop, 1));
        // What the app's CustomerDao gets from Session after logout.
        CustomerDao loggedOut = new CustomerDao(database, () -> {
            throw new IllegalStateException("No user is signed in");
        });
        OrderService afterLogout = new OrderService(new OrderDao(database), loggedOut);
        assertEquals(List.of(order), afterLogout.search("", null), "names and totals are not encrypted");
        DataAccessException e = assertThrows(DataAccessException.class, () -> afterLogout.details(order.id()));
        assertEquals("Customer data is encrypted and nobody is signed in", e.getMessage());
        assertFalse(e.getMessage().contains("555"));
    }
}
