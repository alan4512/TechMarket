package kg.ecla.techmarket.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import kg.ecla.techmarket.dao.ReportDao;
import kg.ecla.techmarket.model.ReportPeriod;
import kg.ecla.techmarket.model.SalesPoint;
import kg.ecla.techmarket.model.SalesReport;

/**
 * The rules of the Reports page: which days a date filter covers, how the timeline is grouped, and the average
 * order value. The figures themselves come from {@link ReportDao}; only COMPLETED orders count as sales.
 */
public class ReportService {

    /** How many products, categories and customers the three rankings show. */
    public static final int TOP_LIMIT = 5;

    private final ReportDao dao;
    private final Clock clock;

    public ReportService(ReportDao dao) {
        this(dao, Clock.systemDefaultZone());
    }

    /** @param clock gives "today"; the app uses the computer's clock and time zone, like the dates of new orders */
    public ReportService(ReportDao dao, Clock clock) {
        this.dao = dao;
        this.clock = clock;
    }

    /**
     * The report for one date filter. Every period ends today and includes today:
     * Today is 1 day, Last 7 days is today and the 6 days before it, Last 30 days today and the 29 before it,
     * This month the 1st of the month up to today. All time has no limit, so it also counts orders dated after
     * today, which the app itself never creates.
     *
     * @throws kg.ecla.techmarket.db.DataAccessException if the database cannot be read
     */
    public SalesReport load(ReportPeriod period) {
        Objects.requireNonNull(period, "period");
        LocalDate today = LocalDate.now(clock);
        LocalDate from = switch (period) {
            case TODAY -> today;
            case LAST_7_DAYS -> today.minusDays(6);
            case LAST_30_DAYS -> today.minusDays(29);
            case THIS_MONTH -> today.withDayOfMonth(1);
            case ALL_TIME -> null;
        };
        LocalDate to = from == null ? null : today;
        boolean byMonth = period == ReportPeriod.ALL_TIME;

        ReportDao.Snapshot data = dao.load(from, to == null ? null : to.plusDays(1), byMonth, TOP_LIMIT);
        ReportDao.Totals totals = data.totals();
        List<SalesPoint> timeline = byMonth ? everyMonth(data.timeline()) : everyDay(data.timeline(), from, to);
        return new SalesReport(period, from, to,
                totals.totalOrders(), totals.completedOrders(), totals.cancelledOrders(),
                totals.revenue(), totals.unitsSold(), average(totals.revenue(), totals.completedOrders()),
                byMonth, timeline, data.topProducts(), data.topCategories(), data.topCustomers(), data.inventory());
    }

    /** Revenue per completed order, rounded half-up to cents; zero, not an error, when nothing was completed. */
    static BigDecimal average(BigDecimal revenue, int completedOrders) {
        if (completedOrders == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return revenue.divide(BigDecimal.valueOf(completedOrders), 2, RoundingMode.HALF_UP);
    }

    /** One point for each day from {@code from} to {@code to}; a day without sales gets zero, so the axis has no gaps. */
    private static List<SalesPoint> everyDay(List<SalesPoint> points, LocalDate from, LocalDate to) {
        Map<String, SalesPoint> byDay = index(points);
        List<SalesPoint> days = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            days.add(byDay.getOrDefault(day.toString(), zero(day.toString())));
        }
        return days;
    }

    /** One point for each month from the first month with sales to the last; empty when there are no sales. */
    private static List<SalesPoint> everyMonth(List<SalesPoint> points) {
        if (points.isEmpty()) {
            return List.of();
        }
        Map<String, SalesPoint> byMonth = index(points);
        YearMonth last = YearMonth.parse(points.get(points.size() - 1).period());
        List<SalesPoint> months = new ArrayList<>();
        for (YearMonth month = YearMonth.parse(points.get(0).period()); !month.isAfter(last); month = month.plusMonths(1)) {
            months.add(byMonth.getOrDefault(month.toString(), zero(month.toString())));
        }
        return months;
    }

    private static Map<String, SalesPoint> index(List<SalesPoint> points) {
        Map<String, SalesPoint> map = new HashMap<>();
        for (SalesPoint point : points) {
            map.put(point.period(), point);
        }
        return map;
    }

    private static SalesPoint zero(String period) {
        return new SalesPoint(period, 0, BigDecimal.ZERO.setScale(2));
    }
}
