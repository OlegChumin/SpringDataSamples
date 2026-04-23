package demo.tx.config;

import demo.tx.clickhouse.ClickHousePaymentAnalyticsWriter;
import demo.tx.outbox.InMemoryPublishedEventLog;
import demo.tx.payment.PaymentAnalyticsWriter;
import javax.sql.DataSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Явная инфраструктурная конфигурация учебного проекта.
 *
 * <p>Здесь создаются вспомогательные бины, которые помогают показать несколько ключевых идей:
 *
 * <ul>
 *     <li>Spring transaction abstraction работает поверх {@link PlatformTransactionManager};</li>
 *     <li>{@link TransactionTemplate} полезен там, где нужно тонко контролировать границы транзакции;</li>
 *     <li>для {@code NESTED} в учебном примере используется отдельный
 *     {@link DataSourceTransactionManager}, потому что с JPA/Hibernate эта семантика ограничена;</li>
 *     <li>запись в ClickHouse подключается отдельно и не участвует в транзакции PostgreSQL.</li>
 * </ul>
 */
@Configuration
public class InfrastructureConfiguration {

    /**
     * Создает JDBC transaction manager для сценариев с savepoint и {@code Propagation.NESTED}.
     *
     * <p>Основной менеджер транзакций в приложении для JPA будет создан Spring Boot автоматически
     * как {@code JpaTransactionManager}. Для честной демонстрации {@code NESTED} удобнее иметь
     * отдельный JDBC-менеджер с savepoint support.
     *
     * @param dataSource основной DataSource PostgreSQL
     * @return JDBC transaction manager с включенными nested transaction
     */
    @Bean
    public PlatformTransactionManager jdbcTransactionManager(DataSource dataSource) {
        DataSourceTransactionManager manager = new DataSourceTransactionManager(dataSource);
        manager.setNestedTransactionAllowed(true);
        return manager;
    }

    /**
     * Создает {@link TransactionTemplate} с дефолтной семантикой {@code REQUIRED}.
     *
     * @param transactionManager основной менеджер транзакций приложения
     * @return transaction template
     */
    @Bean
    public TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager) {
        return new TransactionTemplate(transactionManager);
    }

    /**
     * Создает отдельный {@link TransactionTemplate} для примеров programmatic transaction
     * c уровнем изоляции {@code READ_COMMITTED}.
     *
     * @param transactionManager основной менеджер транзакций
     * @return настроенный transaction template
     */
    @Bean
    public TransactionTemplate readCommittedTransactionTemplate(PlatformTransactionManager transactionManager) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        return template;
    }

    /**
     * Создает JDBC template для низкоуровневых примеров.
     *
     * <p>Он используется в тех сценариях, где важно показать разницу между транзакцией JDBC
     * и абстракцией Spring поверх JPA.
     *
     * @param dataSource основной DataSource
     * @return jdbc template
     */
    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    /**
     * Реестр опубликованных outbox-событий для демонстрации идемпотентности и повторных публикаций.
     *
     * @return in-memory журнал публикаций
     */
    @Bean
    public InMemoryPublishedEventLog inMemoryPublishedEventLog() {
        return new InMemoryPublishedEventLog();
    }

    /**
     * Выбирает реальную либо no-op реализацию записи в аналитическое хранилище.
     *
     * <p>Если ClickHouse не включен, сценарии все равно могут запускаться и честно показывать,
     * что транзакция PostgreSQL живет отдельно от аналитической записи.
     *
     * @param properties настройки ClickHouse
     * @param dataSourceProvider провайдер реального writer-а
     * @return реализация {@link PaymentAnalyticsWriter}
     */
    @Bean
    public PaymentAnalyticsWriter paymentAnalyticsWriter(
            ClickHouseProperties properties,
            ObjectProvider<ClickHousePaymentAnalyticsWriter> dataSourceProvider
    ) {
        if (properties.enabled()) {
            return dataSourceProvider.getIfAvailable();
        }
        return event -> {
        };
    }
}
