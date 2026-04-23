package demo.tx.postgres;

import demo.tx.config.TransactionStudyProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Медленная реализация внешнего fraud-check клиента.
 *
 * <p>Это намеренно учебная заглушка. Она нужна, чтобы воспроизвести anti-pattern:
 * внешняя зависимость вызывается внутри транзакции, из-за чего транзакция становится длинной.
 */
@Component
public class SlowFraudCheckClient implements FraudCheckClient {

    private static final Logger log = LoggerFactory.getLogger(SlowFraudCheckClient.class);

    private final TransactionStudyProperties properties;

    /**
     * Создает клиента с настраиваемой задержкой.
     *
     * @param properties свойства проекта
     */
    public SlowFraudCheckClient(TransactionStudyProperties properties) {
        this.properties = properties;
    }

    /**
     * Искусственно ждет, имитируя внешний вызов.
     *
     * @param orderId идентификатор заказа
     */
    @Override
    public void verify(String orderId) {
        try {
            log.info("[fraud-check] checking order {}", orderId);
            Thread.sleep(properties.fraudCheckDelay().toMillis());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Fraud check interrupted", exception);
        }
    }
}
