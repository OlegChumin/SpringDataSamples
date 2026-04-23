package demo.tx.programmatic;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Примеры программного управления транзакциями.
 *
 * <p>Нужны для случаев, когда декларативного {@code @Transactional} недостаточно:
 * например, требуется построить несколько независимых блоков с разной семантикой
 * в одном методе или динамически выбрать параметры транзакции.
 */
@Service
public class ProgrammaticTransactionService {

    private final TransactionTemplate transactionTemplate;
    private final PlatformTransactionManager transactionManager;
    private final PaymentRepository paymentRepository;
    private final TxLog txLog;

    /**
     * Создает сервис программных транзакций.
     */
    public ProgrammaticTransactionService(
            TransactionTemplate transactionTemplate,
            PlatformTransactionManager transactionManager,
            PaymentRepository paymentRepository,
            TxLog txLog
    ) {
        this.transactionTemplate = transactionTemplate;
        this.transactionManager = transactionManager;
        this.paymentRepository = paymentRepository;
        this.txLog = txLog;
    }

    /**
     * Создает платеж через {@link TransactionTemplate}.
     *
     * @param orderId идентификатор заказа
     * @return сохраненный платеж
     */
    public Payment createWithTemplate(String orderId) {
        return transactionTemplate.execute(status -> {
            txLog.log("programmatic", "createWithTemplate");
            return paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.valueOf(33)));
        });
    }

    /**
     * Создает короткую транзакцию с явным выбором изоляции через прямой API transaction manager-а.
     *
     * <p>Это более низкоуровневый код, чем {@code @Transactional}. Он полезен там, где
     * рамки и параметры транзакции нужно вычислять программно.
     *
     * @param orderId идентификатор заказа
     * @return сохраненный платеж
     */
    public Payment createWithDirectManager(String orderId) {
        DefaultTransactionDefinition definition = new DefaultTransactionDefinition();
        definition.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        definition.setName("programmatic-direct-manager");
        var status = transactionManager.getTransaction(definition);
        try {
            txLog.log("programmatic", "createWithDirectManager");
            Payment payment = paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.valueOf(44)));
            transactionManager.commit(status);
            return payment;
        } catch (RuntimeException exception) {
            transactionManager.rollback(status);
            throw exception;
        }
    }
}
