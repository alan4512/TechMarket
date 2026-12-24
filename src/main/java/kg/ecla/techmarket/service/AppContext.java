package kg.ecla.techmarket.service;

import kg.ecla.techmarket.dao.DashboardDao;
import kg.ecla.techmarket.dao.UserDao;
import kg.ecla.techmarket.db.Database;
import kg.ecla.techmarket.security.LoginLockout;

/** Wires the database, DAOs and services together once at startup (simple manual dependency injection). */
public final class AppContext {

    private static Database database;
    private static AuthService authService;
    private static DashboardService dashboardService;

    private AppContext() {
    }

    public static synchronized void initialize(Database db) {
        db.initSchema();
        database = db;
        authService = new AuthService(new UserDao(db), new LoginLockout());
        dashboardService = new DashboardService(new DashboardDao(db));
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
}
