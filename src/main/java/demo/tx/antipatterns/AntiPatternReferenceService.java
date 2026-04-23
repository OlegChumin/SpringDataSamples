package demo.tx.antipatterns;

import demo.tx.clickhouse.NaiveDualWriteService;
import demo.tx.outbox.OutboxPublisher;
import demo.tx.payment.PaymentApplicationService;
import demo.tx.postgres.PostgresTransactionPatternsService;
import demo.tx.proxy.ProxyExposureService;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Каталог антипримеров и исправленных вариантов.
 *
 * <p>Этот класс не содержит собственной сложной логики. Его задача учебная: дать одну точку,
 * из которой видно, где в проекте лежат плохие сценарии и чем они заменяются.
 *
 * <p>Особенно полезен вместе с README, когда разработчик хочет быстро перейти от списка
 * антипаттернов к конкретным классам и тестам.
 */
@Service
public class AntiPatternReferenceService {

    private final ProxyExposureService proxyExposureService;
    private final NaiveDualWriteService naiveDualWriteService;
    private final PaymentApplicationService paymentApplicationService;
    private final OutboxPublisher outboxPublisher;
    private final PostgresTransactionPatternsService postgresTransactionPatternsService;

    /**
     * Создает каталог антипримеров.
     */
    public AntiPatternReferenceService(
            ProxyExposureService proxyExposureService,
            NaiveDualWriteService naiveDualWriteService,
            PaymentApplicationService paymentApplicationService,
            OutboxPublisher outboxPublisher,
            PostgresTransactionPatternsService postgresTransactionPatternsService
    ) {
        this.proxyExposureService = proxyExposureService;
        this.naiveDualWriteService = naiveDualWriteService;
        this.paymentApplicationService = paymentApplicationService;
        this.outboxPublisher = outboxPublisher;
        this.postgresTransactionPatternsService = postgresTransactionPatternsService;
    }

    /**
     * Плохой пример: self-invocation ломает ожидания от {@code @Transactional}.
     *
     * @return была ли активна транзакция
     */
    public boolean badSelfInvocation() {
        return proxyExposureService.selfInvocationBreaksTransactional();
    }

    /**
     * Хороший пример: вызов идет через proxy.
     *
     * @return была ли активна транзакция
     */
    public boolean fixedSelfInvocation() {
        return proxyExposureService.selfInvocationViaProxyWorks();
    }

    /**
     * Плохой пример: наивный dual-write PostgreSQL + ClickHouse.
     *
     * @param orderId идентификатор заказа
     */
    public void badNaiveDualWrite(String orderId) {
        naiveDualWriteService.createPaymentAndAnalyticsThenFail(orderId, BigDecimal.TEN);
    }

    /**
     * Хороший пример: платеж фиксируется в PostgreSQL, а аналитика публикуется через outbox.
     *
     * @param orderId идентификатор заказа
     */
    public void fixedOutboxFlow(String orderId) {
        paymentApplicationService.registerPayment(orderId, BigDecimal.TEN);
        outboxPublisher.publishPendingEvents();
    }

    /**
     * Плохой пример: внешний вызов внутри длинной транзакции.
     *
     * @param paymentId идентификатор платежа
     */
    public void badLongRunningTransaction(UUID paymentId) {
        postgresTransactionPatternsService.longRunningTransactionWithExternalCall(paymentId);
    }

    /**
     * Хороший пример: внешний вызов вынесен до короткой транзакции.
     *
     * @param paymentId идентификатор платежа
     */
    public void fixedShortTransaction(UUID paymentId) {
        postgresTransactionPatternsService.shortTransactionAfterExternalCall(paymentId);
    }
}
