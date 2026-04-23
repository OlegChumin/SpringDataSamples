package demo.tx.support;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Базовый класс интеграционных тестов с реальным PostgreSQL через Testcontainers.
 *
 * <p>Тесты проекта intentionally не используют in-memory БД, потому что поведение транзакций,
 * блокировок и уровней изоляции важно показывать именно на PostgreSQL.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
public abstract class AbstractIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRESQL_CONTAINER = new PostgreSQLContainer<>("postgres:16")
            .withDatabaseName("tx_demo")
            .withUsername("tx")
            .withPassword("tx");

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    /**
     * Подставляет параметры контейнера в Spring context.
     *
     * @param registry реестр динамических свойств
     */
    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRESQL_CONTAINER::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRESQL_CONTAINER::getUsername);
        registry.add("spring.datasource.password", POSTGRESQL_CONTAINER::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("demo.tx.clickhouse.enabled", () -> "false");
    }

    /**
     * Чистит основные таблицы после каждого теста.
     */
    @AfterEach
    void cleanupDatabase() {
        jdbcTemplate.execute("delete from payment_outbox");
        jdbcTemplate.execute("delete from payment_audit");
        jdbcTemplate.execute("delete from payments");
    }
}
