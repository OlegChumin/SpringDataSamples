package demo.tx.jpa;

import demo.tx.common.PaymentFixtures;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentAuditRepository;
import demo.tx.payment.PaymentRepository;
import demo.tx.payment.PaymentStatus;
import demo.tx.support.AbstractIntegrationTest;
import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Интеграционные тесты JPA/Hibernate нюансов.
 */
class JpaTransactionLabIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JpaTransactionLabService jpaTransactionLabService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentAuditRepository paymentAuditRepository;

    @Test
    void dirtyCheckingFlushesStateWithoutExplicitSaveCall() {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("dirty", java.math.BigDecimal.TEN));

        jpaTransactionLabService.dirtyCheckingReservesPayment(payment.getId());

        Payment reloaded = paymentRepository.findById(payment.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(PaymentStatus.RESERVED);
        assertThat(paymentAuditRepository.findAllByPaymentId(payment.getId())).hasSize(1);
    }

    @Test
    void flushDoesNotMeanCommit() {
        assertThatThrownBy(() -> jpaTransactionLabService.flushThenRollback("flush-rollback"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(paymentRepository.findByOrderId("flush-rollback")).isEmpty();
    }

    @Test
    void firstLevelCacheReturnsSameManagedInstance() {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("cache", java.math.BigDecimal.TEN));
        assertThat(jpaTransactionLabService.sameManagedInstanceInsideTransaction(payment.getId())).isTrue();
    }

    @Test
    void lazyCollectionFailsOutsideTransactionWhenOpenInViewDisabled() {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("lazy", java.math.BigDecimal.TEN));
        jpaTransactionLabService.dirtyCheckingReservesPayment(payment.getId());
        Payment detached = jpaTransactionLabService.loadDetachedPayment(payment.getId());

        assertThatThrownBy(() -> jpaTransactionLabService.accessLazyOutsideTransaction(detached))
                .isInstanceOf(LazyInitializationException.class);
    }

    @Test
    void bulkUpdateLeavesManagedEntityStaleUntilContextIsCleared() {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("bulk", java.math.BigDecimal.TEN));

        assertThat(jpaTransactionLabService.bulkUpdateLeavesManagedEntityStale(payment.getId())).isEqualTo(PaymentStatus.NEW);
        assertThat(jpaTransactionLabService.bulkUpdateThenClearContext(payment.getId())).isEqualTo(PaymentStatus.FAILED);
    }

    @Test
    void readOnlyFlagIsOnlyHintAndDoesNotPreventJdbcWrite() {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("readonly", java.math.BigDecimal.TEN));

        jpaTransactionLabService.readOnlyDoesNotBlockJdbcWrite(payment.getId());

        assertThat(paymentRepository.findById(payment.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.FAILED);
    }
}
