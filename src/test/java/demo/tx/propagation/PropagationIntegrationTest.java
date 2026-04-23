package demo.tx.propagation;

import demo.tx.common.PaymentFixtures;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentAuditRepository;
import demo.tx.payment.PaymentRepository;
import demo.tx.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Интеграционные тесты propagation-режимов.
 */
class PropagationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private PropagationScenarioService propagationScenarioService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentAuditRepository paymentAuditRepository;

    @Test
    void requiredParticipatesInExistingTransaction() {
        assertThat(propagationScenarioService.requiredInsideRequired()).isTrue();
    }

    @Test
    void requiresNewCommitsEvenIfOuterTransactionRollsBack() {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("requires-new-test", java.math.BigDecimal.TEN));

        assertThatThrownBy(() -> propagationScenarioService.outerRollbackButInnerRequiresNewCommits(payment.getId()))
                .isInstanceOf(IllegalStateException.class);

        assertThat(paymentRepository.findById(payment.getId()).orElseThrow().getStatus()).isEqualTo(demo.tx.payment.PaymentStatus.NEW);
        assertThat(paymentAuditRepository.findAllByPaymentId(payment.getId())).hasSize(1);
    }

    @Test
    void supportsWithoutTransactionDoesNotCreateTransaction() {
        assertThat(propagationScenarioService.supportsWithoutTransaction()).isFalse();
    }

    @Test
    void supportsInsideTransactionParticipates() {
        assertThat(propagationScenarioService.supportsInsideTransaction()).isTrue();
    }

    @Test
    void mandatoryFailsWithoutExistingTransaction() {
        assertThatThrownBy(propagationScenarioService::mandatoryWithoutTransaction)
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void neverFailsWhenTransactionAlreadyExists() {
        assertThatThrownBy(propagationScenarioService::neverInsideTransaction)
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void notSupportedSuspendsExistingTransaction() {
        assertThat(propagationScenarioService.notSupportedInsideTransaction()).isFalse();
    }

    @Test
    void nestedUsesSavepointAndKeepsOuterChanges() {
        assertThat(propagationScenarioService.nestedSavepointScenario()).isEqualTo(1);
    }
}
