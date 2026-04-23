package demo.tx.events;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Коллектор всех фаз {@code @TransactionalEventListener}.
 *
 * <p>Вместо печати "магии" в консоль слушатель складывает факты вызова в память.
 * Так интеграционные тесты могут точно проверять:
 *
 * <ul>
 *     <li>что было вызвано до commit;</li>
 *     <li>что сработало только после commit;</li>
 *     <li>что появилось после rollback;</li>
 *     <li>как ведет себя AFTER_COMPLETION.</li>
 * </ul>
 */
@Component
public class PaymentLifecycleListener {

    private final List<String> phases = new ArrayList<>();

    /**
     * BEFORE_COMMIT listener.
     *
     * @param event событие платежа
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void beforeCommit(PaymentLifecycleEvent event) {
        phases.add("BEFORE_COMMIT:" + event.type());
    }

    /**
     * AFTER_COMMIT listener.
     *
     * @param event событие платежа
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(PaymentLifecycleEvent event) {
        phases.add("AFTER_COMMIT:" + event.type());
    }

    /**
     * AFTER_ROLLBACK listener.
     *
     * @param event событие платежа
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void afterRollback(PaymentLifecycleEvent event) {
        phases.add("AFTER_ROLLBACK:" + event.type());
    }

    /**
     * AFTER_COMPLETION listener.
     *
     * @param event событие платежа
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMPLETION)
    public void afterCompletion(PaymentLifecycleEvent event) {
        phases.add("AFTER_COMPLETION:" + event.type());
    }

    /**
     * Возвращает накопленные фазы вызова.
     *
     * @return копия списка фаз
     */
    public List<String> phases() {
        return List.copyOf(phases);
    }

    /**
     * Очищает накопленные фазы между тестами.
     */
    public void reset() {
        phases.clear();
    }
}
