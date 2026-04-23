package demo.tx.proxy;

import demo.tx.common.TxLog;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Сервис для демонстрации proxy-based ограничений Spring transactions.
 *
 * <p>Все основные ловушки декларативных транзакций происходят из того, что Spring обычно
 * применяет их через AOP-прокси. Значит, interceptor срабатывает только когда вызов
 * проходит через proxy, а не при прямом вызове {@code this.someMethod()}.
 */
@Service
public class ProxyExposureService {

    private final TxLog txLog;
    private final ProxyExposureService selfProxy;

    /**
     * Создает сервис демонстрации proxy-based поведения.
     *
     * <p>Ссылка на самого себя внедряется лениво, чтобы получить именно Spring proxy,
     * а не "сырой" объект. Это нужно для исправленного сценария self-invocation.
     *
     * @param txLog логгер транзакционного контекста
     * @param selfProxy прокси на самого себя
     */
    public ProxyExposureService(TxLog txLog, @Lazy ProxyExposureService selfProxy) {
        this.txLog = txLog;
        this.selfProxy = selfProxy;
    }

    /**
     * Плохой сценарий: внутренний вызов транзакционного метода через {@code this}.
     *
     * @return была ли реально активна транзакция внутри внутреннего метода
     */
    public boolean selfInvocationBreaksTransactional() {
        return internalTransactionalProbe();
    }

    /**
     * Исправленный сценарий: вызов идет через Spring proxy.
     *
     * @return была ли активна транзакция
     */
    public boolean selfInvocationViaProxyWorks() {
        return selfProxy.internalTransactionalProbe();
    }

    /**
     * Ложный антипример: {@code @Transactional} на private-методе.
     *
     * <p>Такой метод прокси не может перехватить, поэтому ожидание транзакции ошибочно.
     *
     * @return была ли активна транзакция
     */
    public boolean privateTransactionalMethodDoesNotWork() {
        return privateTransactionalProbe();
    }

    /**
     * Еще один антипример: final-метод у CGLIB proxy.
     *
     * <p>Финальный метод нельзя переопределить, поэтому interceptor Spring не встраивается.
     *
     * @return была ли активна транзакция
     */
    @Transactional
    public final boolean finalTransactionalMethodDoesNotWork() {
        txLog.log("proxy", "finalTransactionalMethodDoesNotWork");
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    /**
     * Правильный проксируемый метод.
     *
     * @return признак активной транзакции
     */
    @Transactional
    public boolean internalTransactionalProbe() {
        txLog.log("proxy", "internalTransactionalProbe");
        return TransactionSynchronizationManager.isActualTransactionActive();
    }

    @Transactional
    private boolean privateTransactionalProbe() {
        txLog.log("proxy", "privateTransactionalProbe");
        return TransactionSynchronizationManager.isActualTransactionActive();
    }
}
