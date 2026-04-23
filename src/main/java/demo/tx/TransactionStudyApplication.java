package demo.tx;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Главная точка входа учебного проекта.
 *
 * <p>Проект intentionally собран как набор тематических пакетов, а не как CRUD-пример.
 * Отсюда можно запускать приложение локально, подключаться к PostgreSQL и при необходимости
 * включать профиль {@code clickhouse} для сценариев с аналитической записью.
 *
 * <p>Сама точка входа не управляет транзакциями напрямую, но включает инфраструктуру,
 * необходимую для демонстрации того, как Spring создает прокси, открывает транзакции,
 * коммитит их и выполняет rollback.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class TransactionStudyApplication {

    /**
     * Запускает Spring Boot приложение.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        SpringApplication.run(TransactionStudyApplication.class, args);
    }
}
