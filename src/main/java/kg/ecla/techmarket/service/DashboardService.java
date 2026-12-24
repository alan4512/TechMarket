package kg.ecla.techmarket.service;

import kg.ecla.techmarket.dao.DashboardDao;
import kg.ecla.techmarket.model.DashboardData;

/** Collects all dashboard figures from the database. */
public class DashboardService {

    private static final int LIST_LIMIT = 6;
    private static final int CHART_MONTHS = 6;

    private final DashboardDao dao;

    public DashboardService(DashboardDao dao) {
        this.dao = dao;
    }

    public DashboardData load() {
        return new DashboardData(
                dao.countRows("products"), dao.countRows("customers"), dao.countRows("orders"),
                dao.totalRevenue(), dao.countLowStock(), dao.findLowStock(LIST_LIMIT),
                dao.findRecentOrders(LIST_LIMIT), dao.findMonthlySales(CHART_MONTHS));
    }
}
