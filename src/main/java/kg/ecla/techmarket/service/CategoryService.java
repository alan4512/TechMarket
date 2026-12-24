package kg.ecla.techmarket.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.model.Category;

/** Category rules: unique name of 2-50 characters, optional description of up to 200 characters. */
public class CategoryService {

    public static final String NAME = "name";
    public static final String DESCRIPTION = "description";
    static final int MAX_NAME_LENGTH = 50;
    static final int MAX_DESCRIPTION_LENGTH = 200;
    private static final String DUPLICATE_NAME = "A category with this name already exists";

    private final CategoryDao dao;

    public CategoryService(CategoryDao dao) {
        this.dao = dao;
    }

    public List<Category> findAll() {
        return dao.findAll();
    }

    public Category create(String name, String description) throws ValidationException {
        String cleanName = trim(name);
        String cleanDescription = trim(description);
        Map<String, String> errors = new LinkedHashMap<>();
        validateName(cleanName, errors);
        if (cleanDescription.length() > MAX_DESCRIPTION_LENGTH) {
            errors.put(DESCRIPTION, "Description must be at most " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Category category = new Category(0, cleanName, cleanDescription.isEmpty() ? null : cleanDescription);
        try {
            return new Category(dao.insert(category), category.name(), category.description());
        } catch (ConstraintViolationException e) {
            // The UNIQUE constraint is the safety net if the name was taken after our check.
            if (e.type() == ConstraintViolationException.Type.UNIQUE) {
                throw new ValidationException(Map.of(NAME, DUPLICATE_NAME));
            }
            throw e;
        }
    }

    private void validateName(String name, Map<String, String> errors) {
        if (name.isEmpty()) {
            errors.put(NAME, "Category name is required");
        } else if (name.length() < 2) {
            errors.put(NAME, "Name must be at least 2 characters");
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.put(NAME, "Name must be at most " + MAX_NAME_LENGTH + " characters");
        } else if (dao.existsByName(name, 0)) {
            errors.put(NAME, DUPLICATE_NAME);
        }
    }

    private static String trim(String text) {
        return text == null ? "" : text.trim();
    }
}
