package demo.tx.common;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Утилита для явного логирования текущего транзакционного контекста.
 *
 * <p>TRACE-логи Spring уже показывают открытие и завершение транзакций, но в учебном проекте
 * полезно иметь еще и компактный лог с собственным префиксом сценария. Так проще видеть:
 *
 * <ul>
 *     <li>есть ли вообще активная транзакция;</li>
 *     <li>является ли она read-only;</li>
 *     <li>какое имя у текущей транзакции;</li>
 *     <li>какой JDBC connection реально привязан к потоку.</li>
 * </ul>
 *
 * <p>Это особенно полезно при разборе proxy-based поведения, self-invocation и propagation.
 */
@Component
public class TxLog {

    private static final Logger log = LoggerFactory.getLogger(TxLog.class);

    private final DataSource dataSource;

    /**
     * Создает логгер транзакционных границ.
     *
     * @param dataSource основной DataSource приложения
     */
    public TxLog(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Пишет в лог состояние текущего транзакционного контекста.
     *
     * @param scenario человекочитаемый идентификатор сценария
     * @param message произвольное пояснение
     */
    public void log(String scenario, String message) {
        Connection connection = DataSourceUtils.getConnection(dataSource);
        try {
            log.info(
                    "[{}] {} | txActive={} txName={} readOnly={} syncActive={} connection={} autocommit={} isolation={}",
                    scenario,
                    message,
                    TransactionSynchronizationManager.isActualTransactionActive(),
                    TransactionSynchronizationManager.getCurrentTransactionName(),
                    TransactionSynchronizationManager.isCurrentTransactionReadOnly(),
                    TransactionSynchronizationManager.isSynchronizationActive(),
                    Integer.toHexString(System.identityHashCode(connection)),
                    connection.getAutoCommit(),
                    isolationName(connection.getTransactionIsolation())
            );
        } catch (SQLException exception) {
            throw new IllegalStateException("Не удалось прочитать состояние JDBC connection", exception);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private String isolationName(int isolation) {
        return switch (isolation) {
            case Connection.TRANSACTION_READ_UNCOMMITTED -> "READ_UNCOMMITTED";
            case Connection.TRANSACTION_READ_COMMITTED -> "READ_COMMITTED";
            case Connection.TRANSACTION_REPEATABLE_READ -> "REPEATABLE_READ";
            case Connection.TRANSACTION_SERIALIZABLE -> "SERIALIZABLE";
            default -> "DEFAULT";
        };
    }
}
