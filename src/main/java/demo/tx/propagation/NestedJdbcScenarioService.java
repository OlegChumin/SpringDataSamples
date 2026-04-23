package demo.tx.propagation;

import demo.tx.common.TxLog;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Честная демонстрация {@code Propagation.NESTED} через JDBC savepoints.
 *
 * <p>Для JPA/Hibernate nested semantics ограничена и зависит от transaction manager-а.
 * Поэтому учебный пример сделан поверх отдельного {@code DataSourceTransactionManager}.
 * Это позволяет не симулировать ложное поведение.
 */
@Service
public class NestedJdbcScenarioService {

    private final JdbcTemplate jdbcTemplate;
    private final TxLog txLog;

    /**
     * Создает nested JDBC-сервис.
     */
    public NestedJdbcScenarioService(JdbcTemplate jdbcTemplate, TxLog txLog) {
        this.jdbcTemplate = jdbcTemplate;
        this.txLog = txLog;
    }

    /**
     * Внешняя транзакция вставляет одну запись, inner nested вставляет вторую и откатывается.
     *
     * @return количество surviving записей
     */
    @Transactional(transactionManager = "jdbcTransactionManager")
    public int outerWithNestedRollback() {
        UUID paymentId = insertPayment("nested-" + System.nanoTime());
        insertAudit(paymentId, "outer audit");
        try {
            nestedPart(paymentId);
        } catch (IllegalStateException ignored) {
            txLog.log("nested", "inner nested rolled back to savepoint");
        }
        return jdbcTemplate.queryForObject(
                "select count(*) from payment_audit where payment_id = ?",
                Integer.class,
                paymentId
        );
    }

    /**
     * Внутренний nested-блок, который откатывается к savepoint.
     *
     * @param paymentId идентификатор платежа
     */
    @Transactional(transactionManager = "jdbcTransactionManager", propagation = Propagation.NESTED)
    public void nestedPart(UUID paymentId) {
        insertAudit(paymentId, "nested audit");
        throw new IllegalStateException("rollback nested savepoint");
    }

    private UUID insertPayment(String orderId) {
        UUID paymentId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into payments(id, order_id, amount, status, version, created_at) values (?, ?, 10.00, 'NEW', 0, now())",
                paymentId,
                orderId
        );
        return paymentId;
    }

    private void insertAudit(UUID paymentId, String message) {
        jdbcTemplate.update(
                "insert into payment_audit(payment_id, message, created_at) values (?, ?, now())",
                paymentId,
                message
        );
    }
}
