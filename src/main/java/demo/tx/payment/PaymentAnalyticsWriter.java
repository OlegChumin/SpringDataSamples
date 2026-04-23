package demo.tx.payment;

/**
 * Абстракция записи аналитического события.
 *
 * <p>В проекте это принципиально отдельный интерфейс. Он нужен, чтобы четко отделить:
 *
 * <ul>
 *     <li>OLTP-транзакцию PostgreSQL;</li>
 *     <li>внешнюю аналитическую запись в ClickHouse или любую другую систему;</li>
 *     <li>учебные тесты, где writer можно подменить на стаб или in-memory реализацию.</li>
 * </ul>
 */
public interface PaymentAnalyticsWriter {

    /**
     * Пишет аналитическое событие.
     *
     * <p>Важно: вызов этого метода не образует общей ACID-транзакции с PostgreSQL.
     *
     * @param event аналитическое событие
     */
    void write(PaymentAnalyticsEvent event);
}
