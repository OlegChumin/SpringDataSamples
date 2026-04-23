package demo.tx.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Данные, отправляемые в аналитическое хранилище.
 *
 * <p>Выделение отдельного DTO принципиально важно для демонстрации: между доменной записью
 * в PostgreSQL и аналитической записью в ClickHouse лежит явная граница. Это уже не одна
 * и та же ORM-сущность и не одна и та же транзакция.
 *
 * @param eventId идентификатор события
 * @param paymentId идентификатор платежа
 * @param orderId идентификатор заказа
 * @param amount сумма
 * @param status статус платежа
 * @param createdAt время формирования события
 */
public record PaymentAnalyticsEvent(
        UUID eventId,
        UUID paymentId,
        String orderId,
        BigDecimal amount,
        PaymentStatus status,
        Instant createdAt
) {

    /**
     * Строит аналитическое событие на основе текущего состояния платежа.
     *
     * @param payment платеж
     * @return аналитическое событие
     */
    public static PaymentAnalyticsEvent from(Payment payment) {
        return new PaymentAnalyticsEvent(
                UUID.randomUUID(),
                payment.getId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getStatus(),
                Instant.now()
        );
    }
}
