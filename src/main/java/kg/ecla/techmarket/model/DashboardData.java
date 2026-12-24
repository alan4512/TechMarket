package kg.ecla.techmarket.model;

import java.util.List;

/** Everything the dashboard screen needs, loaded in one go. */
public record DashboardData(int productCount, int customerCount, int orderCount, double revenue,
                            int lowStockCount, List<LowStockItem> lowStock,
                            List<RecentOrder> recentOrders, List<MonthlySales> monthlySales) {
}
