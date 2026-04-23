package demo.tx.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки подключения к ClickHouse.
 *
 * <p>Свойства вынесены отдельно, чтобы в проекте было видно важное различие между
 * полноценным OLTP-источником данных PostgreSQL и аналитическим хранилищем ClickHouse.
 * Наличие этих настроек само по себе не делает запись в PostgreSQL и ClickHouse
 * одной транзакцией. Наоборот, этот класс помогает явно показать, что это две разные
 * инфраструктурные зависимости с разными гарантиями.
 *
 * @param enabled включена ли реальная запись в ClickHouse
 * @param jdbcUrl JDBC URL ClickHouse
 * @param username имя пользователя
 * @param password пароль
 */
@ConfigurationProperties(prefix = "demo.tx.clickhouse")
public record ClickHouseProperties(
        boolean enabled,
        String jdbcUrl,
        String username,
        String password
) {
}
