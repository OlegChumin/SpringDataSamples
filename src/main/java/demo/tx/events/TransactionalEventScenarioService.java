package demo.tx.events;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Учебные сценарии для {@code @TransactionalEventListener}.
 *
 * <p>Ключевая идея раздела: listener в фазе {@code AFTER_COMMIT} не равен простому вызову
 * метода внутри транзакции. Он будет вызван только если commit действительно произошел.
 */
@Service
public class TransactionalEventScenarioService {

    private final ApplicationEventPublisher applicationEventPublisher;

    /**
     * Создает сервис event-сценариев.
     *
     * @param applicationEventPublisher publisher Spring events
     */
    public TransactionalEventScenarioService(ApplicationEventPublisher applicationEventPublisher) {
        this.applicationEventPublisher = applicationEventPublisher;
    }

    /**
     * Публикует событие и успешно коммитится.
     */
    @Transactional
    public void commitEvent() {
        applicationEventPublisher.publishEvent(PaymentLifecycleEvent.created(java.util.UUID.randomUUID(), "event-commit"));
    }

    /**
     * Публикует событие, но затем откатывает транзакцию.
     */
    @Transactional
    public void rollbackEvent() {
        applicationEventPublisher.publishEvent(PaymentLifecycleEvent.created(java.util.UUID.randomUUID(), "event-rollback"));
        throw new IllegalStateException("rollback after event");
    }

    /**
     * Публикует событие вне транзакции.
     *
     * <p>{@code @TransactionalEventListener} по умолчанию не будет вызван без транзакции.
     */
    public void publishWithoutTransaction() {
        applicationEventPublisher.publishEvent(PaymentLifecycleEvent.created(java.util.UUID.randomUUID(), "no-tx"));
    }
}
