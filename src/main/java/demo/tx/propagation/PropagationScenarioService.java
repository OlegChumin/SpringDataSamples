package demo.tx.propagation;

import demo.tx.common.TxLog;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Оркестратор живых сценариев propagation.
 *
 * <p>Этот сервис показывает не только "happy path", но и неожиданные эффекты:
 *
 * <ul>
 *     <li>{@code REQUIRES_NEW} переживает rollback внешней транзакции;</li>
 *     <li>{@code SUPPORTS} без внешней транзакции не создает новую;</li>
 *     <li>{@code NOT_SUPPORTED} временно выводит код из транзакционного контекста;</li>
 *     <li>{@code MANDATORY} и {@code NEVER} валятся, если окружение им не подходит.</li>
 * </ul>
 */
@Service
public class PropagationScenarioService {

    private final PaymentRepository paymentRepository;
    private final PropagationProbeService propagationProbeService;
    private final NestedJdbcScenarioService nestedJdbcScenarioService;
    private final TxLog txLog;

    /**
     * Создает orchestrator propagation-сценариев.
     */
    public PropagationScenarioService(
            PaymentRepository paymentRepository,
            PropagationProbeService propagationProbeService,
            NestedJdbcScenarioService nestedJdbcScenarioService,
            TxLog txLog
    ) {
        this.paymentRepository = paymentRepository;
        this.propagationProbeService = propagationProbeService;
        this.nestedJdbcScenarioService = nestedJdbcScenarioService;
        this.txLog = txLog;
    }

    /**
     * REQUIRED внутри REQUIRED работает в одной транзакции.
     *
     * @return признак активности транзакции внутри inner-метода
     */
    @Transactional
    public boolean requiredInsideRequired() {
        Payment payment = paymentRepository.save(Payment.newPayment(UUID.randomUUID(), "required-" + System.nanoTime(), BigDecimal.TEN));
        txLog.log("propagation", "requiredInsideRequired outer");
        return propagationProbeService.required(payment.getId(), "required inner");
    }

    /**
     * Демонстрирует, что {@code REQUIRES_NEW} коммитится независимо.
     *
     * @param paymentId идентификатор уже существующего платежа
     */
    @Transactional
    public void outerRollbackButInnerRequiresNewCommits(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        payment.reserve();
        propagationProbeService.requiresNew(payment.getId(), "independent audit");
        throw new IllegalStateException("Внешняя транзакция должна откатиться");
    }

    /**
     * SUPPORTS без внешней транзакции не создает новую.
     *
     * @return признак активности транзакции
     */
    public boolean supportsWithoutTransaction() {
        return propagationProbeService.supports();
    }

    /**
     * SUPPORTS внутри транзакции участвует в уже существующей.
     *
     * @return признак активности транзакции
     */
    @Transactional
    public boolean supportsInsideTransaction() {
        return propagationProbeService.supports();
    }

    /**
     * MANDATORY без внешней транзакции завершится исключением.
     *
     * @throws IllegalTransactionStateException если транзакции нет
     */
    public void mandatoryWithoutTransaction() {
        propagationProbeService.mandatory();
    }

    /**
     * NEVER внутри транзакции завершится исключением.
     */
    @Transactional
    public void neverInsideTransaction() {
        propagationProbeService.never();
    }

    /**
     * NOT_SUPPORTED внутри транзакции временно выключает участие в ней.
     *
     * @return признак активности транзакции во внутреннем методе
     */
    @Transactional
    public boolean notSupportedInsideTransaction() {
        txLog.log("propagation", "notSupportedInsideTransaction outer active=" + TransactionSynchronizationManager.isActualTransactionActive());
        return propagationProbeService.notSupported();
    }

    /**
     * NESTED через JDBC savepoint: inner rollback не обязан откатывать outer transaction.
     *
     * @return количество записей аудита, переживших nested rollback
     */
    public int nestedSavepointScenario() {
        return nestedJdbcScenarioService.outerWithNestedRollback();
    }
}
