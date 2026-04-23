package demo.tx.rollback;

import demo.tx.payment.PaymentRepository;
import demo.tx.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.UnexpectedRollbackException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Интеграционные тесты rollback rules.
 */
class RollbackIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private RollbackProbeService rollbackProbeService;

    @Autowired
    private RollbackScenarioService rollbackScenarioService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void runtimeExceptionTriggersRollback() {
        assertThatThrownBy(() -> rollbackProbeService.rollbackOnRuntimeException("runtime"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(paymentRepository.findByOrderId("runtime")).isEmpty();
    }

    @Test
    void checkedExceptionDoesNotRollbackByDefault() {
        assertThatThrownBy(() -> rollbackProbeService.noRollbackOnCheckedException("checked"))
                .isInstanceOf(CheckedBusinessException.class);
        assertThat(paymentRepository.findByOrderId("checked")).isPresent();
    }

    @Test
    void checkedExceptionCanRollbackWhenRollbackForConfigured() {
        assertThatThrownBy(() -> rollbackProbeService.rollbackForCheckedException("checked-rb"))
                .isInstanceOf(CheckedBusinessException.class);
        assertThat(paymentRepository.findByOrderId("checked-rb")).isEmpty();
    }

    @Test
    void setRollbackOnlyRollsBackEvenWithoutThrownException() {
        rollbackProbeService.markRollbackOnly("rollback-only");
        assertThat(paymentRepository.findByOrderId("rollback-only")).isEmpty();
    }

    @Test
    void unexpectedRollbackExceptionAppearsWhenInnerSilentlyMarksRollbackOnly() {
        assertThatThrownBy(() -> rollbackScenarioService.outerThinksEverythingIsFine("unexpected"))
                .isInstanceOf(UnexpectedRollbackException.class);
        assertThat(paymentRepository.findByOrderId("unexpected")).isEmpty();
    }
}
