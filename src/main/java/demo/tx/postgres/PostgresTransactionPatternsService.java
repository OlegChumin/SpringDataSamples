package demo.tx.postgres;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PostgreSQL-специфичные сценарии блокировок, длинных транзакций и retry.
 *
 * <p>Здесь собраны именно те вещи, которые разработчик реально встречает в production:
 * row-level locking, {@code SELECT FOR UPDATE}, deadlock, optimistic locking, retry и вред
 * длинных транзакций.
 */
@Service
public class PostgresTransactionPatternsService {

    private final PaymentRepository paymentRepository;
    private final JdbcTemplate jdbcTemplate;
    private final FraudCheckClient fraudCheckClient;
    private final TxLog txLog;

    /**
     * Создает PostgreSQL-сервис.
     */
    public PostgresTransactionPatternsService(
            PaymentRepository paymentRepository,
            JdbcTemplate jdbcTemplate,
            FraudCheckClient fraudCheckClient,
            TxLog txLog
    ) {
        this.paymentRepository = paymentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.fraudCheckClient = fraudCheckClient;
        this.txLog = txLog;
    }

    /**
     * Плохой сценарий: внешняя проверка выполняется внутри транзакции.
     *
     * @param paymentId идентификатор платежа
     */
    @Transactional
    public void longRunningTransactionWithExternalCall(UUID paymentId) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        fraudCheckClient.verify(payment.getOrderId());
        payment.reserve();
        txLog.log("postgres", "long transaction kept lock during external call");
    }

    /**
     * Исправленный сценарий: внешний вызов делается до входа в транзакцию.
     *
     * @param paymentId идентификатор платежа
     */
    public void shortTransactionAfterExternalCall(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        fraudCheckClient.verify(payment.getOrderId());
        reserveAfterFraudCheck(paymentId);
    }

    /**
     * Короткий транзакционный блок после внешнего вызова.
     *
     * @param paymentId идентификатор платежа
     */
    @Transactional
    public void reserveAfterFraudCheck(UUID paymentId) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        payment.reserve();
        txLog.log("postgres", "short transaction after external call");
    }

    /**
     * Лочит строку через {@code SELECT FOR UPDATE} и переводит статус.
     *
     * @param paymentId идентификатор платежа
     */
    @Transactional
    public void reserveWithPessimisticLock(UUID paymentId) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        payment.reserve();
    }

    /**
     * Демонстрирует optimistic locking через {@code @Version}.
     *
     * @param paymentId идентификатор платежа
     * @return новый статус
     * @throws ObjectOptimisticLockingFailureException при конкурентном обновлении
     */
    @Transactional
    public Payment updateWithOptimisticLock(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        payment.complete();
        return payment;
    }

    /**
     * Выполняет минимальный deadlock-сценарий, пытаясь захватить две строки в разном порядке.
     *
     * @param first первый платеж
     * @param second второй платеж
     */
    @Transactional
    public void lockTwoRows(UUID first, UUID second) {
        jdbcTemplate.execute("set local lock_timeout = '3s'");
        paymentRepository.findByIdForUpdate(first).orElseThrow();
        sleep(300);
        paymentRepository.findByIdForUpdate(second).orElseThrow();
    }

    /**
     * Простой retry для транзиентных ошибок PostgreSQL.
     *
     * <p>В production retry обычно строят через библиотеку вроде Spring Retry, но здесь
     * полезно показать саму идею без лишней магии.
     *
     * @param action действие, которое может словить deadlock или serialization failure
     */
    public void retryOnTransientFailure(Runnable action) {
        int attempts = 0;
        while (true) {
            try {
                attempts++;
                action.run();
                return;
            } catch (TransientDataAccessException exception) {
                if (attempts >= 3) {
                    throw exception;
                }
            }
        }
    }

    /**
     * Создает новый платеж для PostgreSQL-сценариев.
     *
     * @param orderId идентификатор заказа
     * @return платеж
     */
    @Transactional
    public Payment createPayment(String orderId) {
        return paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.valueOf(25)));
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", exception);
        }
    }
}
