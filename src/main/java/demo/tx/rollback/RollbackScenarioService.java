package demo.tx.rollback;

import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Transactional;

/**
 * Оркестратор rollback-сценариев верхнего уровня.
 *
 * <p>Нужен для демонстрации реального production-кейса: внутренний метод silently помечает
 * транзакцию как rollback-only, а внешний сервис продолжает работу и ожидает commit.
 * В итоге на завершении транзакции прилетает {@link UnexpectedRollbackException}.
 */
@Service
public class RollbackScenarioService {

    private final PaymentRepository paymentRepository;
    private final RollbackProbeService rollbackProbeService;

    /**
     * Создает orchestrator rollback-сценариев.
     */
    public RollbackScenarioService(PaymentRepository paymentRepository, RollbackProbeService rollbackProbeService) {
        this.paymentRepository = paymentRepository;
        this.rollbackProbeService = rollbackProbeService;
    }

    /**
     * Демонстрирует {@link UnexpectedRollbackException}.
     *
     * @param orderId идентификатор заказа
     * @throws UnexpectedRollbackException если inner-метод silently пометил rollback-only
     */
    @Transactional
    public void outerThinksEverythingIsFine(String orderId) {
        paymentRepository.save(Payment.newPayment(UUID.randomUUID(), orderId, BigDecimal.valueOf(42)));
        rollbackProbeService.innerMarksRollbackOnly(orderId + "-inner");
    }
}
