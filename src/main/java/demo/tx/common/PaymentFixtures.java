package demo.tx.common;

import demo.tx.payment.Payment;
import demo.tx.payment.PaymentStatus;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Фабрика учебных тестовых данных.
 *
 * <p>Наличие отдельной фабрики упрощает интеграционные тесты и делает их более читаемыми.
 * Это не про транзакции напрямую, но помогает не смешивать важную транзакционную семантику
 * с шумом из-за создания сущностей.
 */
public final class PaymentFixtures {

    private PaymentFixtures() {
    }

    /**
     * Создает платеж в статусе {@link PaymentStatus#NEW}.
     *
     * @param orderId идентификатор заказа
     * @param amount сумма
     * @return новый платеж
     */
    public static Payment newPayment(String orderId, BigDecimal amount) {
        return Payment.newPayment(UUID.randomUUID(), orderId, amount);
    }
}
