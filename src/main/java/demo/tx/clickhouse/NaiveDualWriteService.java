package demo.tx.clickhouse;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentAnalyticsEvent;
import demo.tx.payment.PaymentAnalyticsWriter;
import demo.tx.payment.PaymentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Наивный dual-write антипример: PostgreSQL + ClickHouse внутри одного метода.
 *
 * <p>Этот код выглядит правдоподобно и часто встречается в production, но он опасен.
 * Аннотация {@code @Transactional} управляет только локальной транзакцией PostgreSQL.
 * Если аналитическая запись уже ушла в ClickHouse, а commit PostgreSQL затем не случился,
 * система получит рассинхрон.
 *
 * <p>Класс оставлен в проекте именно как антипример. Его не нужно копировать в реальные системы.
 */
@Service
public class NaiveDualWriteService {

    private final PaymentRepository paymentRepository;
    private final PaymentAnalyticsWriter paymentAnalyticsWriter;
    private final TxLog txLog;

    /**
     * Создает антипример dual-write.
     */
    public NaiveDualWriteService(
            PaymentRepository paymentRepository,
            PaymentAnalyticsWriter paymentAnalyticsWriter,
            TxLog txLog
    ) {
        this.paymentRepository = paymentRepository;
        this.paymentAnalyticsWriter = paymentAnalyticsWriter;
        this.txLog = txLog;
    }

    /**
     * Пытается выполнить бизнес-запись и аналитическую запись как будто это одна транзакция.
     *
     * <p>После записи в аналитику метод искусственно падает. PostgreSQL откатывается,
     * а внешняя запись уже могла успеть уйти.
     *
     * @param orderId идентификатор заказа
     * @param amount сумма
     */
    @Transactional
    public void createPaymentAndAnalyticsThenFail(String orderId, BigDecimal amount) {
        txLog.log("clickhouse-bad", "start dual write");
        Payment payment = paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, amount));
        paymentAnalyticsWriter.write(PaymentAnalyticsEvent.from(payment));
        throw new IllegalStateException("После аналитической записи произошла ошибка до commit PostgreSQL");
    }
}
