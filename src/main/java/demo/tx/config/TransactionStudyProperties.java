package demo.tx.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Общие учебные настройки проекта.
 *
 * <p>Сейчас сюда вынесена только задержка внешней fraud-check проверки. Этот параметр
 * нужен для демонстрации того, почему внешние вызовы внутри длинной транзакции вредны:
 * соединение и блокировки удерживаются дольше, чем этого требует работа с БД.
 *
 * @param fraudCheckDelay искусственная задержка внешнего вызова
 */
@ConfigurationProperties(prefix = "demo.tx")
public record TransactionStudyProperties(Duration fraudCheckDelay) {
}
