package kg.ecla.techmarket.service;

import java.util.Map;

import kg.ecla.techmarket.util.Messages;

/**
 * User input or a business rule was rejected. Either carries one message per form field
 * ({@link #fieldErrors()}) or a single general message. All messages are safe to show in the UI.
 */
public class ValidationException extends Exception {

    private final Map<String, String> fieldErrors;

    public ValidationException(String message) {
        super(message);
        this.fieldErrors = Map.of();
    }

    public ValidationException(Map<String, String> fieldErrors) {
        super(Messages.get("error.fields"));
        this.fieldErrors = Map.copyOf(fieldErrors);
    }

    /** Field key (for example {@code ProductService.PRICE}) to message; empty for a general error. */
    public Map<String, String> fieldErrors() {
        return fieldErrors;
    }
}
