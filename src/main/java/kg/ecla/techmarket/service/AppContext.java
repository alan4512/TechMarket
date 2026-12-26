package kg.ecla.techmarket.service;

import kg.ecla.techmarket.dao.CategoryDao;
import kg.ecla.techmarket.dao.CustomerDao;
import kg.ecla.techmarket.dao.DashboardDao;
import kg.ecla.techmarket.dao.OrderDao;
import kg.ecla.techmarket.dao.ProductDao;
import kg.ecla.techmarket.dao.ReportDao;
import kg.ecla.techmarket.dao.UserDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.security.LoginLockout;
import kg.ecla.techmarket.security.Session;

/** Wires the database, DAOs and services together once at startup (simple manual dependency injection). */
public final class AppContext {

    private static Database database;
    private static AuthService authService;
    private static DashboardService dashboardService;
    private static CategoryService categoryService;
    private static ProductService productService;
    private static CustomerService customerService;
    private static OrderService orderService;
    private static ReportService reportService;
    private static BackupService backupService;
    private static LanguageService languageService;

    private AppContext() {
    }

    public static synchronized void initialize(Database db) {
        db.initSchema();
        database = db;
        authService = new AuthService(new UserDao(db), new LoginLockout());
        dashboardService = new DashboardService(new DashboardDao(db));
        categoryService = new CategoryService(new CategoryDao(db));
        productService = new ProductService(new ProductDao(db));
        // The customer DAO asks the session for the key on every call; the key itself stays in Session only.
        CustomerDao customerDao = new CustomerDao(db, Session::encryptionKey);
        customerService = new CustomerService(customerDao);
        // Orders read their customer's phone and address through the same DAO, so with the same session key.
        orderService = new OrderService(new OrderDao(db), customerDao);
        reportService = new ReportService(new ReportDao(db));
        backupService = new BackupService(db, authService);
        languageService = new LanguageService(db.file());
    }

    public static Database database() {
        return database;
    }

    public static AuthService auth() {
        return authService;
    }

    public static DashboardService dashboard() {
        return dashboardService;
    }

    public static CategoryService categories() {
        return categoryService;
    }

    public static ProductService products() {
        return productService;
    }

    public static CustomerService customers() {
        return customerService;
    }

    public static OrderService orders() {
        return orderService;
    }

    public static ReportService reports() {
        return reportService;
    }

    public static BackupService backups() {
        return backupService;
    }

    public static LanguageService languages() {
        return languageService;
    }
}
