package demo.tx.clickhouse;

import demo.tx.config.ClickHouseProperties;
import demo.tx.payment.PaymentAnalyticsEvent;
import demo.tx.payment.PaymentAnalyticsWriter;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Реальная запись аналитических событий в ClickHouse.
 *
 * <p>Класс намеренно не пытается участвовать в Spring-managed транзакции PostgreSQL.
 * Он открывает собственное JDBC-соединение к ClickHouse и выполняет отдельную запись.
 *
 * <p>Это и есть честная демонстрация основной идеи раздела: даже если вызвать этот writer
 * внутри метода с {@code @Transactional}, никакой общей ACID-транзакции между PostgreSQL
 * и ClickHouse не появится.
 */
@Component
public class ClickHousePaymentAnalyticsWriter implements PaymentAnalyticsWriter {

    private static final Logger log = LoggerFactory.getLogger(ClickHousePaymentAnalyticsWriter.class);

    private final ClickHouseProperties properties;

    /**
     * Создает writer для ClickHouse.
     *
     * @param properties настройки подключения
     */
    public ClickHousePaymentAnalyticsWriter(ClickHouseProperties properties) {
        this.properties = properties;
    }

    /**
     * Выполняет независимую вставку аналитического события в ClickHouse.
     *
     * @param event аналитическое событие
     */
    @Override
    public void write(PaymentAnalyticsEvent event) {
        try (var connection = DriverManager.getConnection(
                properties.jdbcUrl(),
                properties.username(),
                properties.password()
        ); PreparedStatement statement = connection.prepareStatement(
                """
                        INSERT INTO payment_analytics(event_id, payment_id, order_id, amount, status, created_at)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """
        )) {
            statement.setString(1, event.eventId().toString());
            statement.setString(2, event.paymentId().toString());
            statement.setString(3, event.orderId());
            statement.setBigDecimal(4, event.amount());
            statement.setString(5, event.status().name());
            statement.setObject(6, event.createdAt());
            statement.executeUpdate();
            log.info("[clickhouse] inserted analytics event {}", event.eventId());
        } catch (SQLException exception) {
            throw new IllegalStateException("Не удалось записать событие в ClickHouse", exception);
        }
    }
}
