package demo.tx.postgres;

import demo.tx.common.PaymentFixtures;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import demo.tx.payment.PaymentStatus;
import demo.tx.support.AbstractIntegrationTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционные тесты PostgreSQL-специфичных сценариев.
 */
class PostgresLockingIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private PostgresTransactionPatternsService postgresTransactionPatternsService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void pessimisticLockBlocksSecondTransactionUntilFirstReleasesRow() throws Exception {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("pessimistic", BigDecimal.TEN));
        CountDownLatch firstLocked = new CountDownLatch(1);
        AtomicReference<Duration> duration = new AtomicReference<>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> first = CompletableFuture.runAsync(() -> inTransaction(() -> {
                paymentRepository.findByIdForUpdate(payment.getId()).orElseThrow();
                firstLocked.countDown();
                sleep(1000);
            }), executor);

            CompletableFuture<Void> second = CompletableFuture.runAsync(() -> {
                await(firstLocked);
                Instant started = Instant.now();
                inTransaction(() -> postgresTransactionPatternsService.reserveWithPessimisticLock(payment.getId()));
                duration.set(Duration.between(started, Instant.now()));
            }, executor);

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        }

        assertThat(duration.get()).isGreaterThanOrEqualTo(Duration.ofMillis(900));
        assertThat(paymentRepository.findById(payment.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.RESERVED);
    }

    @Test
    void optimisticLockRejectsSecondConcurrentCommit() throws Exception {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("optimistic", BigDecimal.TEN));
        CountDownLatch bothLoaded = new CountDownLatch(2);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> first = CompletableFuture.runAsync(() -> concurrentOptimisticUpdate(payment.getId(), bothLoaded, failure), executor);
            CompletableFuture<Void> second = CompletableFuture.runAsync(() -> concurrentOptimisticUpdate(payment.getId(), bothLoaded, failure), executor);
            CompletableFuture.allOf(first, second).join();
        }

        assertThat(failure.get()).isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    void deadlockScenarioFailsOneOfTransactions() {
        Payment first = paymentRepository.save(PaymentFixtures.newPayment("deadlock-1", BigDecimal.TEN));
        Payment second = paymentRepository.save(PaymentFixtures.newPayment("deadlock-2", BigDecimal.TEN));
        AtomicReference<Throwable> failure = new AtomicReference<>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> tx1 = CompletableFuture.runAsync(() -> {
                try {
                    postgresTransactionPatternsService.lockTwoRows(first.getId(), second.getId());
                } catch (Throwable throwable) {
                    failure.compareAndSet(null, throwable);
                }
            }, executor);
            CompletableFuture<Void> tx2 = CompletableFuture.runAsync(() -> {
                try {
                    postgresTransactionPatternsService.lockTwoRows(second.getId(), first.getId());
                } catch (Throwable throwable) {
                    failure.compareAndSet(null, throwable);
                }
            }, executor);

            CompletableFuture.allOf(tx1, tx2).join();
        }

        assertThat(failure.get()).isNotNull();
    }

    @Test
    void externalCallShouldBeOutsideShortTransaction() {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("slow-http", BigDecimal.TEN));

        Instant badStart = Instant.now();
        postgresTransactionPatternsService.longRunningTransactionWithExternalCall(payment.getId());
        Duration badDuration = Duration.between(badStart, Instant.now());

        Payment secondPayment = paymentRepository.save(PaymentFixtures.newPayment("short-http", BigDecimal.TEN));
        Instant goodStart = Instant.now();
        postgresTransactionPatternsService.shortTransactionAfterExternalCall(secondPayment.getId());
        Duration goodDuration = Duration.between(goodStart, Instant.now());

        assertThat(badDuration).isGreaterThan(Duration.ofMillis(1200));
        assertThat(goodDuration).isGreaterThan(Duration.ofMillis(1200));
        assertThat(paymentRepository.findById(secondPayment.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.RESERVED);
    }

    private void concurrentOptimisticUpdate(UUID paymentId, CountDownLatch bothLoaded, AtomicReference<Throwable> failure) {
        EntityManager entityManager = entityManagerFactory.createEntityManager();
        entityManager.getTransaction().begin();
        try {
            Payment payment = entityManager.find(Payment.class, paymentId);
            bothLoaded.countDown();
            await(bothLoaded);
            payment.complete();
            entityManager.getTransaction().commit();
        } catch (Throwable throwable) {
            if (entityManager.getTransaction().isActive()) {
                entityManager.getTransaction().rollback();
            }
            failure.compareAndSet(null, throwable);
        } finally {
            entityManager.close();
        }
    }

    private void inTransaction(Runnable action) {
        DefaultTransactionDefinition definition = new DefaultTransactionDefinition();
        definition.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        TransactionTemplate template = new TransactionTemplate(transactionManager, definition);
        template.executeWithoutResult(status -> action.run());
    }

    private void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }
}
