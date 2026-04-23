package demo.tx.outbox;

import demo.tx.common.TxLog;
import demo.tx.payment.OutboxEvent;
import demo.tx.payment.OutboxEventRepository;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentAnalyticsEvent;
import demo.tx.payment.PaymentAnalyticsWriter;
import demo.tx.payment.PaymentRepository;
import demo.tx.payment.PublicationStatus;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Публикатор outbox-событий в аналитический контур.
 *
 * <p>Это центральный "правильный" пример для eventual consistency:
 *
 * <ul>
 *     <li>бизнес-операция и outbox фиксируются одной транзакцией PostgreSQL;</li>
 *     <li>публикация во внешнее хранилище выполняется отдельно;</li>
 *     <li>неудача публикации не откатывает уже закоммиченную бизнес-операцию;</li>
 *     <li>повторный запуск publisher-а может допубликовать ранее неуспешные события.</li>
 * </ul>
 */
@Service
public class OutboxPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAnalyticsWriter paymentAnalyticsWriter;
    private final InMemoryPublishedEventLog publishedEventLog;
    private final TxLog txLog;

    /**
     * Создает публикатор outbox-событий.
     */
    public OutboxPublisher(
            OutboxEventRepository outboxEventRepository,
            PaymentRepository paymentRepository,
            PaymentAnalyticsWriter paymentAnalyticsWriter,
            InMemoryPublishedEventLog publishedEventLog,
            TxLog txLog
    ) {
        this.outboxEventRepository = outboxEventRepository;
        this.paymentRepository = paymentRepository;
        this.paymentAnalyticsWriter = paymentAnalyticsWriter;
        this.publishedEventLog = publishedEventLog;
        this.txLog = txLog;
    }

    /**
     * Публикует все новые и ранее неуспешные события.
     *
     * <p>Сам метод помечен как транзакционный только на уровне работы с PostgreSQL.
     * Запись во внешнее хранилище все равно остается отдельной операцией и не образует
     * общей распределенной транзакции.
     *
     * @return количество обработанных событий
     */
    @Transactional
    public int publishPendingEvents() {
        txLog.log("outbox", "start publishPendingEvents");
        List<OutboxEvent> events = outboxEventRepository.findByPublicationStatusInOrderByCreatedAtAsc(
                List.of(PublicationStatus.NEW, PublicationStatus.FAILED)
        );
        for (OutboxEvent event : events) {
            Payment payment = paymentRepository.findById(event.getPaymentId())
                    .orElseThrow(() -> new IllegalStateException("Платеж не найден для outbox: " + event.getPaymentId()));
            try {
                paymentAnalyticsWriter.write(PaymentAnalyticsEvent.from(payment));
                event.markPublished();
                publishedEventLog.markPublished(event.getId());
            } catch (RuntimeException exception) {
                event.markFailedAttempt();
            }
        }
        txLog.log("outbox", "before commit publishPendingEvents");
        return events.size();
    }
}
