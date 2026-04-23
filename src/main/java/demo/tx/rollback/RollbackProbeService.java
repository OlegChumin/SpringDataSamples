package demo.tx.rollback;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.annotation.Transactional;

/**
 * Сценарии rollback и rollback-only поведения.
 */
@Service
public class RollbackProbeService {

    private final PaymentRepository paymentRepository;
    private final TxLog txLog;

    /**
     * Создает сервис rollback-сценариев.
     */
    public RollbackProbeService(PaymentRepository paymentRepository, TxLog txLog) {
        this.paymentRepository = paymentRepository;
        this.txLog = txLog;
    }

    /**
     * RuntimeException приводит к rollback по умолчанию.
     */
    @Transactional
    public void rollbackOnRuntimeException(String orderId) {
        paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.TEN));
        txLog.log("rollback", "before runtime exception");
        throw new IllegalStateException("runtime rollback");
    }

    /**
     * Checked exception без rollbackFor не откатывает транзакцию по умолчанию.
     *
     * @throws CheckedBusinessException checked exception
     */
    @Transactional
    public void noRollbackOnCheckedException(String orderId) throws CheckedBusinessException {
        paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.TEN));
        throw new CheckedBusinessException("checked exception without rollbackFor");
    }

    /**
     * Checked exception c {@code rollbackFor} уже приводит к rollback.
     *
     * @throws CheckedBusinessException checked exception
     */
    @Transactional(rollbackFor = CheckedBusinessException.class)
    public void rollbackForCheckedException(String orderId) throws CheckedBusinessException {
        paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.TEN));
        throw new CheckedBusinessException("checked exception with rollbackFor");
    }

    /**
     * Явно помечает текущую транзакцию как rollback-only.
     *
     * <p>Это полезно, когда ошибку уже обработали локально, но commit все равно недопустим.
     *
     * @param orderId идентификатор заказа
     */
    @Transactional
    public void markRollbackOnly(String orderId) {
        paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.TEN));
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        txLog.log("rollback", "transaction marked rollback-only");
    }

    /**
     * Внутренний метод ставит rollback-only, но наружу не бросает исключение.
     *
     * <p>Этот сценарий нужен для последующей демонстрации {@code UnexpectedRollbackException}
     * во внешнем сервисе.
     *
     * @param orderId идентификатор заказа
     */
    @Transactional
    public void innerMarksRollbackOnly(String orderId) {
        paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.TEN));
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        txLog.log("rollback", "inner method silently marked rollback-only");
    }
}
