package kg.ecla.techmarket.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.db.ConstraintViolationException;
import kg.ecla.techmarket.model.Category;
import kg.ecla.techmarket.model.CategorySummary;

/**
 * Category rules: a unique name of 2-50 characters (compared case-insensitively in any alphabet), an
 * optional description of up to 200 characters, and a category that still holds products cannot be deleted.
 */
public class CategoryService {

    public static final String NAME = "name";
    public static final String DESCRIPTION = "description";
    static final int MAX_NAME_LENGTH = 50;
    static final int MAX_DESCRIPTION_LENGTH = 200;
    private static final String DUPLICATE_NAME = "A category with this name already exists";
    static final String NO_LONGER_EXISTS = "This category no longer exists. It may have been deleted.";

    private final CategoryDao dao;

    public CategoryService(CategoryDao dao) {
        this.dao = dao;
    }

    public List<Category> findAll() {
        return dao.findAll();
    }

    /** Categories whose name contains {@code nameQuery} (blank means all), each with its number of products. */
    public List<CategorySummary> search(String nameQuery) {
        return dao.search(nameQuery);
    }

    public Category create(String name, String description) throws ValidationException {
        return save(null, name, description);
    }

    /** @throws ValidationException for invalid input, a name already in use, or a category that was deleted */
    public Category update(long id, String name, String description) throws ValidationException {
        return save(id, name, description);
    }

    /**
     * Lets the screen explain why a category cannot be deleted before asking the user to confirm.
     *
     * @throws ValidationException if the category still holds products or no longer exists
     */
    public void checkCanDelete(long id) throws ValidationException {
        findDeletable(id);
    }

    /** Deletes an empty category. @throws ValidationException if it still holds products or no longer exists */
    public void delete(long id) throws ValidationException {
        Category category = findDeletable(id);
        try {
            if (!dao.delete(id)) {
                throw new ValidationException(NO_LONGER_EXISTS);
            }
        } catch (ConstraintViolationException e) {
            // The foreign key (ON DELETE RESTRICT) is the safety net if a product was added after our check.
            if (e.type() == ConstraintViolationException.Type.FOREIGN_KEY) {
                throw new ValidationException(inUseMessage(category.name(), dao.countProducts(id)));
            }
            throw e;
        }
    }

    /** The message shown when someone tries to delete a category that still holds products. */
    static String inUseMessage(String categoryName, int productCount) {
        String start = "\"" + categoryName + "\" cannot be deleted because it contains ";
        return productCount == 1
                ? start + "1 product. Move it to another category or delete it first."
                : start + productCount + " products. Move them to another category or delete them first.";
    }

    private Category save(Long id, String name, String description) throws ValidationException {
        String cleanName = trim(name);
        String cleanDescription = trim(description);
        Map<String, String> errors = new LinkedHashMap<>();
        validateName(cleanName, id == null ? 0 : id, errors);
        if (cleanDescription.length() > MAX_DESCRIPTION_LENGTH) {
            errors.put(DESCRIPTION, "Description must be at most " + MAX_DESCRIPTION_LENGTH + " characters");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        Category category = new Category(id == null ? 0 : id, cleanName,
                cleanDescription.isEmpty() ? null : cleanDescription);
        try {
            if (id == null) {
                return new Category(dao.insert(category), category.name(), category.description());
            }
            if (!dao.update(category)) {
                throw new ValidationException(NO_LONGER_EXISTS);
            }
            return category;
        } catch (ConstraintViolationException e) {
            // The UNIQUE constraint is the safety net if the name was taken after our check.
            if (e.type() == ConstraintViolationException.Type.UNIQUE) {
                throw new ValidationException(Map.of(NAME, DUPLICATE_NAME));
            }
            throw e;
        }
    }

    private Category findDeletable(long id) throws ValidationException {
        Category category = dao.findById(id).orElseThrow(() -> new ValidationException(NO_LONGER_EXISTS));
        int productCount = dao.countProducts(id);
        if (productCount > 0) {
            throw new ValidationException(inUseMessage(category.name(), productCount));
        }
        return category;
    }

    private void validateName(String name, long excludeId, Map<String, String> errors) {
        if (name.isEmpty()) {
            errors.put(NAME, "Category name is required");
        } else if (name.length() < 2) {
            errors.put(NAME, "Name must be at least 2 characters");
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.put(NAME, "Name must be at most " + MAX_NAME_LENGTH + " characters");
        } else if (dao.existsByName(name, excludeId)) {
            errors.put(NAME, DUPLICATE_NAME);
        }
    }

    private static String trim(String text) {
        return text == null ? "" : text.trim();
    }
}
