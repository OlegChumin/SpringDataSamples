package demo.tx.events;

import demo.tx.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Интеграционные тесты {@code @TransactionalEventListener}.
 */
class TransactionalEventsIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TransactionalEventScenarioService transactionalEventScenarioService;

    @Autowired
    private PaymentLifecycleListener paymentLifecycleListener;

    @BeforeEach
    void resetListener() {
        paymentLifecycleListener.reset();
    }

    @Test
    void afterCommitListenerRunsOnlyAfterSuccessfulCommit() {
        transactionalEventScenarioService.commitEvent();

        assertThat(paymentLifecycleListener.phases())
                .containsExactly("BEFORE_COMMIT:CREATED", "AFTER_COMMIT:CREATED", "AFTER_COMPLETION:CREATED");
    }

    @Test
    void rollbackTriggersRollbackAndCompletionPhasesButNotAfterCommit() {
        assertThatThrownBy(transactionalEventScenarioService::rollbackEvent)
                .isInstanceOf(IllegalStateException.class);

        assertThat(paymentLifecycleListener.phases())
                .containsExactly("AFTER_ROLLBACK:CREATED", "AFTER_COMPLETION:CREATED");
    }

    @Test
    void listenerIsNotCalledWhenThereIsNoTransaction() {
        transactionalEventScenarioService.publishWithoutTransaction();
        assertThat(paymentLifecycleListener.phases()).isEmpty();
    }
}
