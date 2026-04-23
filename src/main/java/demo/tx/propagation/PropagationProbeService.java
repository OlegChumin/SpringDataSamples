package demo.tx.propagation;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentAuditRecord;
import demo.tx.payment.PaymentAuditRepository;
import demo.tx.payment.PaymentRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Набор внутренних методов с разными propagation-режимами.
 *
 * <p>Сервис специально выделен отдельно от orchestrator-а, чтобы вызовы гарантированно
 * проходили через Spring proxy и действительно демонстрировали propagation semantics.
 */
@Service
public class PropagationProbeService {

    private final PaymentRepository paymentRepository;
    private final PaymentAuditRepository paymentAuditRepository;
    private final TxLog txLog;

    /**
     * Создает сервис демонстрации propagation.
     */
    public PropagationProbeService(
            PaymentRepository paymentRepository,
            PaymentAuditRepository paymentAuditRepository,
            TxLog txLog
    ) {
        this.paymentRepository = paymentRepository;
        this.paymentAuditRepository = paymentAuditRepository;
        this.txLog = txLog;
    }

    /**
     * REQUIRED: подключается к существующей транзакции или создает новую.
     *
     * @param paymentId идентификатор платежа
     * @param message текст аудита
     * @return признак активной транзакции
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public boolean required(UUID paymentId, String message) {
        txLog.log("propagation", "required");
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        paymentAuditRepository.save(new PaymentAuditRecord(payment, message));
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    /**
     * REQUIRES_NEW: всегда открывает новую независимую транзакцию.
     *
     * @param paymentId идентификатор платежа
     * @param message текст аудита
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void requiresNew(UUID paymentId, String message) {
        txLog.log("propagation", "requiresNew");
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        paymentAuditRepository.save(new PaymentAuditRecord(payment, message));
    }

    /**
     * SUPPORTS: участвует в транзакции только если она уже есть.
     *
     * @return признак активной транзакции
     */
    @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
    public boolean supports() {
        txLog.log("propagation", "supports");
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    /**
     * MANDATORY: требует уже существующую транзакцию.
     *
     * @return признак активной транзакции
     * @throws IllegalTransactionStateException если транзакции нет
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean mandatory() {
        txLog.log("propagation", "mandatory");
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    /**
     * NEVER: запрещает существующую транзакцию.
     *
     * @return признак активной транзакции
     */
    @Transactional(propagation = Propagation.NEVER)
    public boolean never() {
        txLog.log("propagation", "never");
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    /**
     * NOT_SUPPORTED: приостанавливает существующую транзакцию.
     *
     * @return признак активной транзакции
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public boolean notSupported() {
        txLog.log("propagation", "notSupported");
        return TransactionSynchronizationManager.isActualTransactionActive();
    }
}
