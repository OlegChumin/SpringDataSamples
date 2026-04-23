package demo.tx.events;

import java.util.UUID;

/**
 * Доменные события жизненного цикла платежа.
 *
 * <p>Используются в разделе про {@code @TransactionalEventListener}. События публикуются
 * внутри основной транзакции, а слушатели уже решают, в какой фазе жизненного цикла
 * им выполнять свою работу.
 *
 * @param paymentId идентификатор платежа
 * @param orderId идентификатор заказа
 * @param type тип события
 */
public record PaymentLifecycleEvent(UUID paymentId, String orderId, Type type) {

    /**
     * Создает событие создания платежа.
     *
     * @param paymentId идентификатор платежа
     * @param orderId идентификатор заказа
     * @return событие
     */
    public static PaymentLifecycleEvent created(UUID paymentId, String orderId) {
        return new PaymentLifecycleEvent(paymentId, orderId, Type.CREATED);
    }

    /**
     * Создает событие завершения платежа.
     *
     * @param paymentId идентификатор платежа
     * @param orderId идентификатор заказа
     * @return событие
     */
    public static PaymentLifecycleEvent completed(UUID paymentId, String orderId) {
        return new PaymentLifecycleEvent(paymentId, orderId, Type.COMPLETED);
    }

    /**
     * Типы событий жизненного цикла.
     */
    public enum Type {
        CREATED,
        COMPLETED
    }
}
