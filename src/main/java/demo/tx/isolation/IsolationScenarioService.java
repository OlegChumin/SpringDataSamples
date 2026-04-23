package demo.tx.isolation;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import demo.tx.payment.PaymentStatus;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Сценарии уровней изоляции на PostgreSQL.
 *
 * <p>Класс intentionally использует программные транзакции, потому что для конкурентных
 * тестов так проще явно задать уровень изоляции каждой отдельной операции.
 *
 * <p>Особенно важно, что проект не симулирует невозможное:
 *
 * <ul>
 *     <li>PostgreSQL не дает настоящих dirty read даже при запросе READ_UNCOMMITTED;</li>
 *     <li>его READ_UNCOMMITTED фактически ведет себя как READ_COMMITTED;</li>
 *     <li>REPEATABLE_READ в PostgreSQL ближе к snapshot isolation и защищает в том числе
 *     от phantom read в обычных случаях.</li>
 * </ul>
 */
@Service
public class IsolationScenarioService {

    private final PlatformTransactionManager transactionManager;
    private final PaymentRepository paymentRepository;
    private final TxLog txLog;

    /**
     * Создает сервис сценариев изоляции.
     */
    public IsolationScenarioService(
            PlatformTransactionManager transactionManager,
            PaymentRepository paymentRepository,
            TxLog txLog
    ) {
        this.transactionManager = transactionManager;
        this.paymentRepository = paymentRepository;
        this.txLog = txLog;
    }

    /**
     * Выполняет callback внутри транзакции с заданным isolation level.
     *
     * @param isolation isolation constant из {@link TransactionDefinition}
     * @param callback выполняемый код
     * @param <T> тип результата
     * @return результат callback-а
     */
    public <T> T inTransaction(int isolation, Callable<T> callback) {
        DefaultTransactionDefinition definition = new DefaultTransactionDefinition();
        definition.setIsolationLevel(isolation);
        definition.setName("isolation-" + isolation);
        TransactionTemplate template = new TransactionTemplate(transactionManager, definition);
        return template.execute(status -> {
            txLog.log("isolation", "inTransaction isolation=" + isolation);
            try {
                return callback.call();
            } catch (Exception exception) {
                throw new IllegalStateException(exception);
            }
        });
    }

    /**
     * Читает статус платежа.
     *
     * @param paymentId идентификатор платежа
     * @return статус
     */
    public PaymentStatus readStatus(UUID paymentId) {
        return paymentRepository.findById(paymentId).orElseThrow().getStatus();
    }

    /**
     * Читает количество платежей в заданном статусе.
     *
     * @param status статус
     * @return количество
     */
    public long countByStatus(PaymentStatus status) {
        return paymentRepository.findAll().stream().filter(payment -> payment.getStatus() == status).count();
    }

    /**
     * Меняет статус платежа.
     *
     * @param paymentId идентификатор платежа
     * @param status новый статус
     */
    public void updateStatus(UUID paymentId, PaymentStatus status) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        switch (status) {
            case RESERVED -> payment.reserve();
            case COMPLETED -> payment.complete();
            case FAILED -> payment.fail();
            case NEW -> {
            }
        }
    }
}
