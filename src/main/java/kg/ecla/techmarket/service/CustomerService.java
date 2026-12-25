package kg.ecla.techmarket.service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.model.Customer;
import kg.ecla.techmarket.model.CustomerInput;

/**
 * Customer rules:
 * <ul>
 *   <li>name: required, 2-100 characters;</li>
 *   <li>phone: required, 7-15 digits, written with digits, spaces, brackets, hyphens and an optional leading +;</li>
 *   <li>email: optional, in the form name@domain.tld, at most 100 characters;</li>
 *   <li>address: optional, at most 200 characters;</li>
 *   <li>a customer with orders cannot be deleted.</li>
 * </ul>
 * The phone and address are encrypted by {@link CustomerDao}. Messages never repeat what was typed,
 * so personal data cannot end up in an error message.
 */
public class CustomerService {

    public static final String NAME = "name";
    public static final String PHONE = "phone";
    public static final String EMAIL = "email";
    public static final String ADDRESS = "address";

    static final int MAX_NAME_LENGTH = 100;
    static final int MIN_PHONE_DIGITS = 7;
    static final int MAX_PHONE_DIGITS = 15;
    static final int MAX_EMAIL_LENGTH = 100;
    static final int MAX_ADDRESS_LENGTH = 200;
    static final String NO_LONGER_EXISTS = "This customer no longer exists. It may have been deleted.";
    private static final Pattern PHONE_CHARACTERS = Pattern.compile("\\+?[0-9 ()-]+");
    private static final Pattern EMAIL_FORMAT = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");

    private final CustomerDao dao;

    public CustomerService(CustomerDao dao) {
        this.dao = dao;
    }

    /** Customers whose name or email contains {@code query} (blank means all), with phone and address decrypted. */
    public List<Customer> search(String query) {
        return dao.search(query);
    }

    /**
     * Validates the form input and adds a customer ({@code id == null}) or updates an existing one.
     *
     * @return the customer as stored, read back and decrypted from the database
     * @throws ValidationException with one message per invalid field, or a general message
     */
    public Customer save(Long id, CustomerInput input) throws ValidationException {
        Map<String, String> errors = new LinkedHashMap<>();
        String name = validateName(input.name(), errors);
        String phone = validatePhone(input.phone(), errors);
        String email = validateEmail(input.email(), errors);
        String address = validateAddress(input.address(), errors);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        // created_at is only written when the customer is added; an update keeps the original date.
        Customer customer = new Customer(id == null ? 0 : id, name, phone, email, address,
                LocalDate.now().toString(), false);
        long savedId;
        if (id == null) {
            savedId = dao.insert(customer);
        } else if (dao.update(customer)) {
            savedId = id;
        } else {
            throw new ValidationException(NO_LONGER_EXISTS);
        }
        return dao.findById(savedId).orElseThrow(() -> new ValidationException(NO_LONGER_EXISTS));
    }

    /**
     * Lets the screen explain why a customer cannot be deleted before asking the user to confirm.
     *
     * @throws ValidationException if the customer has orders or no longer exists
     */
    public void checkCanDelete(long id) throws ValidationException {
        findDeletable(id);
    }

    /** Deletes a customer without orders. @throws ValidationException if it has orders or no longer exists */
    public void delete(long id) throws ValidationException {
        Customer customer = findDeletable(id);
        try {
            if (!dao.delete(id)) {
                throw new ValidationException(NO_LONGER_EXISTS);
            }
        } catch (ConstraintViolationException e) {
            // The foreign key (ON DELETE RESTRICT) is the safety net if an order was added after our check.
            if (e.type() == ConstraintViolationException.Type.FOREIGN_KEY) {
                throw new ValidationException(inUseMessage(customer.name(), dao.countOrders(id)));
            }
            throw e;
        }
    }

    /** The message shown when someone tries to delete a customer who has orders. */
    static String inUseMessage(String customerName, int orderCount) {
        String start = "\"" + customerName + "\" cannot be deleted because this customer has ";
        String orders = orderCount == 1 ? "1 order" : orderCount + " orders";
        return start + orders + ". Customers with orders are kept for the sales history.";
    }

    private Customer findDeletable(long id) throws ValidationException {
        Customer customer = dao.findById(id).orElseThrow(() -> new ValidationException(NO_LONGER_EXISTS));
        int orderCount = dao.countOrders(id);
        if (orderCount > 0) {
            throw new ValidationException(inUseMessage(customer.name(), orderCount));
        }
        return customer;
    }

    private static String validateName(String raw, Map<String, String> errors) {
        String name = trim(raw);
        if (name.isEmpty()) {
            errors.put(NAME, "Customer name is required");
        } else if (name.length() < 2) {
            errors.put(NAME, "Name must be at least 2 characters");
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.put(NAME, "Name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        return name;
    }

    private static String validatePhone(String raw, Map<String, String> errors) {
        String phone = trim(raw);
        if (phone.isEmpty()) {
            errors.put(PHONE, "Phone is required");
        } else if (!PHONE_CHARACTERS.matcher(phone).matches()) {
            errors.put(PHONE, "Use only digits, spaces, brackets, hyphens and a + at the start");
        } else {
            long digits = phone.chars().filter(ch -> ch >= '0' && ch <= '9').count();
            if (digits < MIN_PHONE_DIGITS || digits > MAX_PHONE_DIGITS) {
                errors.put(PHONE, "Phone must have " + MIN_PHONE_DIGITS + " to " + MAX_PHONE_DIGITS + " digits");
            }
        }
        return phone;
    }

    /** @return the trimmed email, or null if none was entered */
    private static String validateEmail(String raw, Map<String, String> errors) {
        String email = trim(raw);
        if (email.isEmpty()) {
            return null;
        }
        if (email.length() > MAX_EMAIL_LENGTH) {
            errors.put(EMAIL, "Email must be at most " + MAX_EMAIL_LENGTH + " characters");
        } else if (!EMAIL_FORMAT.matcher(email).matches()) {
            errors.put(EMAIL, "Enter a valid email, for example name@example.com");
        }
        return email;
    }

    /** @return the trimmed address, or null if none was entered */
    private static String validateAddress(String raw, Map<String, String> errors) {
        String address = trim(raw);
        if (address.isEmpty()) {
            return null;
        }
        if (address.length() > MAX_ADDRESS_LENGTH) {
            errors.put(ADDRESS, "Address must be at most " + MAX_ADDRESS_LENGTH + " characters");
        }
        return address;
    }

    private static String trim(String text) {
        return text == null ? "" : text.trim();
    }
}
