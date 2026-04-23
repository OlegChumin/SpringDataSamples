package demo.tx.payment;

import demo.tx.common.TxLog;
import demo.tx.events.PaymentLifecycleEvent;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Оркестрационный сервис верхнего уровня для платежной операции.
 *
 * <p>Именно такой сервис в реальном приложении обычно и становится границей транзакции.
 * Он координирует несколько domain/infrastructure операций:
 *
 * <ul>
 *     <li>создание или изменение платежа;</li>
 *     <li>аудит;</li>
 *     <li>создание outbox-события;</li>
 *     <li>публикацию доменного события для {@code @TransactionalEventListener}.</li>
 * </ul>
 *
 * <p>Это хороший пример, потому что транзакционная граница короткая и предсказуемая:
 * внутри нет внешних HTTP-вызовов и тяжелой аналитической логики.
 */
@Service
public class PaymentApplicationService {

    private final PaymentRepository paymentRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final TxLog txLog;

    /**
     * Создает сервис оркестрации платежа.
     *
     * @param paymentRepository репозиторий платежей
     * @param outboxEventRepository репозиторий outbox
     * @param applicationEventPublisher publisher Spring events
     * @param txLog логгер транзакционного контекста
     */
    public PaymentApplicationService(
            PaymentRepository paymentRepository,
            OutboxEventRepository outboxEventRepository,
            ApplicationEventPublisher applicationEventPublisher,
            TxLog txLog
    ) {
        this.paymentRepository = paymentRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.applicationEventPublisher = applicationEventPublisher;
        this.txLog = txLog;
    }

    /**
     * Создает новый платеж, пишет аудит и outbox в одной транзакции PostgreSQL.
     *
     * <p>Это базовый "хороший" пример транзакции сервисного слоя. Если происходит ошибка,
     * откатывается и сам платеж, и его аудит, и запись в outbox.
     *
     * @param orderId идентификатор заказа
     * @param amount сумма
     * @return сохраненный платеж
     */
    @Transactional
    public Payment registerPayment(String orderId, BigDecimal amount) {
        txLog.log("payment-app", "start registerPayment");
        Payment payment = Payment.newPayment(UUID.randomUUID(), orderId, amount);
        payment.addAudit("Платеж создан");
        Payment saved = paymentRepository.save(payment);
        outboxEventRepository.save(OutboxEvent.newEvent(saved, "PAYMENT_CREATED"));
        applicationEventPublisher.publishEvent(PaymentLifecycleEvent.created(saved.getId(), saved.getOrderId()));
        txLog.log("payment-app", "before commit registerPayment");
        return saved;
    }

    /**
     * Завершает платеж в рамках транзакции и создает outbox-событие для аналитики.
     *
     * @param paymentId идентификатор платежа
     * @return обновленный платеж
     */
    @Transactional
    public Payment completePayment(UUID paymentId) {
        txLog.log("payment-app", "start completePayment");
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Платеж не найден: " + paymentId));
        payment.complete();
        payment.addAudit("Платеж завершен");
        outboxEventRepository.save(OutboxEvent.newEvent(payment, "PAYMENT_COMPLETED"));
        applicationEventPublisher.publishEvent(PaymentLifecycleEvent.completed(paymentId, payment.getOrderId()));
        txLog.log("payment-app", "before commit completePayment");
        return payment;
    }
}
