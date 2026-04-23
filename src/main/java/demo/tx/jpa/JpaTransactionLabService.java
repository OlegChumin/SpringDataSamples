package demo.tx.jpa;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import demo.tx.payment.PaymentStatus;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.LazyInitializationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Учебная лаборатория по JPA/Hibernate нюансам.
 *
 * <p>Здесь сосредоточены сценарии, которые в обычных CRUD-демках часто вообще не объясняют:
 * dirty checking, flush vs commit, first-level cache, lazy loading, bulk update и readOnly.
 */
@Service
public class JpaTransactionLabService {

    private final PaymentRepository paymentRepository;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;
    private final TxLog txLog;

    /**
     * Создает JPA-лабораторию.
     */
    public JpaTransactionLabService(
            PaymentRepository paymentRepository,
            EntityManager entityManager,
            JdbcTemplate jdbcTemplate,
            TxLog txLog
    ) {
        this.paymentRepository = paymentRepository;
        this.entityManager = entityManager;
        this.jdbcTemplate = jdbcTemplate;
        this.txLog = txLog;
    }

    /**
     * Демонстрирует dirty checking: сущность меняется без явного {@code save}.
     *
     * @param paymentId идентификатор платежа
     */
    @Transactional
    public void dirtyCheckingReservesPayment(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        payment.reserve();
        payment.addAudit("Статус изменен dirty checking");
        txLog.log("jpa", "entity mutated without explicit save");
    }

    /**
     * Выполняет flush, а затем делает rollback.
     *
     * <p>SQL уходит в БД уже на flush, но это еще не commit. После исключения запись
     * должна исчезнуть, что очень важно для правильного понимания JPA.
     *
     * @param orderId идентификатор заказа
     */
    @Transactional
    public void flushThenRollback(String orderId) {
        paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.valueOf(50)));
        entityManager.flush();
        txLog.log("jpa", "flush executed before rollback");
        throw new IllegalStateException("rollback after flush");
    }

    /**
     * Демонстрирует first-level cache: два чтения внутри транзакции вернут один и тот же объект.
     *
     * @param paymentId идентификатор платежа
     * @return true, если объект в памяти один и тот же
     */
    @Transactional(readOnly = true)
    public boolean sameManagedInstanceInsideTransaction(UUID paymentId) {
        Payment first = paymentRepository.findById(paymentId).orElseThrow();
        Payment second = paymentRepository.findById(paymentId).orElseThrow();
        return first == second;
    }

    /**
     * Загружает платеж и возвращает его в detached-состоянии.
     *
     * <p>Это подготовка для теста с {@link LazyInitializationException}.
     *
     * @param paymentId идентификатор платежа
     * @return detached entity
     */
    @Transactional(readOnly = true)
    public Payment loadDetachedPayment(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        entityManager.detach(payment);
        return payment;
    }

    /**
     * Пытается прочитать lazy-коллекцию вне транзакции.
     *
     * @param payment detached entity
     * @return количество записей аудита
     * @throws LazyInitializationException при доступе вне persistence context
     */
    public int accessLazyOutsideTransaction(Payment payment) {
        return payment.getAudits().size();
    }

    /**
     * Демонстрирует рассинхронизацию persistence context после bulk update.
     *
     * @param paymentId идентификатор платежа
     * @return статус в уже загруженной managed entity после bulk update
     */
    @Transactional
    public PaymentStatus bulkUpdateLeavesManagedEntityStale(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        paymentRepository.bulkUpdateStatus(paymentId, PaymentStatus.FAILED);
        txLog.log("jpa", "bulk update executed");
        return payment.getStatus();
    }

    /**
     * Явная очистка persistence context после bulk update.
     *
     * @param paymentId идентификатор платежа
     * @return актуальный статус из БД
     */
    @Transactional
    public PaymentStatus bulkUpdateThenClearContext(UUID paymentId) {
        paymentRepository.bulkUpdateStatus(paymentId, PaymentStatus.FAILED);
        entityManager.clear();
        return paymentRepository.findById(paymentId).orElseThrow().getStatus();
    }

    /**
     * Показывает, что {@code readOnly=true} не дает железной гарантии от записи.
     *
     * <p>Spring и Hibernate воспринимают read-only как оптимизационный hint, а не как
     * системный запрет на DML. Через JDBC update запись все равно пройдет.
     *
     * @param paymentId идентификатор платежа
     */
    @Transactional(readOnly = true)
    public void readOnlyDoesNotBlockJdbcWrite(UUID paymentId) {
        jdbcTemplate.update("update payments set status = 'FAILED' where id = ?", paymentId);
    }
}
