package demo.tx.basics;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Базовые сценарии для объяснения того, что вообще делает Spring при работе с транзакциями.
 *
 * <p>Здесь соседствуют три вида работы:
 *
 * <ul>
 *     <li>обычный код с {@code @Transactional};</li>
 *     <li>programmatic transaction через {@link TransactionTemplate};</li>
 *     <li>низкоуровневый JDBC-вызов без явной транзакции.</li>
 * </ul>
 *
 * <p>Это помогает увидеть разницу между autocommit режимом JDBC и transaction abstraction Spring.
 */
@Service
public class TransactionBasicsService {

    private final PaymentRepository paymentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final PlatformTransactionManager transactionManager;
    private final TxLog txLog;

    /**
     * Создает сервис базовых транзакционных сценариев.
     */
    public TransactionBasicsService(
            PaymentRepository paymentRepository,
            JdbcTemplate jdbcTemplate,
            TransactionTemplate transactionTemplate,
            PlatformTransactionManager transactionManager,
            TxLog txLog
    ) {
        this.paymentRepository = paymentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
        this.transactionManager = transactionManager;
        this.txLog = txLog;
    }

    /**
     * Создает платеж обычным декларативным способом через {@code @Transactional}.
     *
     * @param orderId идентификатор заказа
     * @return сохраненный платеж
     */
    @Transactional
    public Payment createViaTransactional(String orderId) {
        txLog.log("basics", "createViaTransactional");
        return paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.valueOf(100)));
    }

    /**
     * Создает платеж через {@link TransactionTemplate}.
     *
     * <p>Этот вариант полезен, когда нужна программная, а не декларативная транзакция.
     * Например, если границы нужно строить динамически или по частям.
     *
     * @param orderId идентификатор заказа
     * @return сохраненный платеж
     */
    public Payment createViaTemplate(String orderId) {
        return transactionTemplate.execute(status -> {
            txLog.log("basics", "createViaTemplate");
            return paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.valueOf(120)));
        });
    }

    /**
     * Выполняет JDBC-вставку вне Spring-managed транзакции.
     *
     * <p>Именно этот сценарий помогает объяснить autocommit: если вызывающий код не создал
     * транзакцию сам, одиночный JDBC statement будет зафиксирован сразу.
     *
     * @return количество вставленных строк
     */
    public int insertAuditWithoutExplicitTransaction() {
        txLog.log("basics", "insertAuditWithoutExplicitTransaction");
        return jdbcTemplate.update(
                "insert into payments(id, order_id, amount, status, version, created_at) values (?, ?, ?, ?, ?, now())",
                UUID.randomUUID(),
                "jdbc-autocommit-" + System.nanoTime(),
                BigDecimal.ONE,
                "NEW",
                0L
        );
    }

    /**
     * Возвращает активный transaction manager.
     *
     * <p>Метод нужен исключительно для README и тестов, чтобы явно показать наличие
     * {@link PlatformTransactionManager} как ядра Spring transaction abstraction.
     *
     * @return transaction manager
     */
    public PlatformTransactionManager transactionManager() {
        return transactionManager;
    }
}
