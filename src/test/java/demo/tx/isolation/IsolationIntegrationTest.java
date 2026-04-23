package demo.tx.isolation;

import demo.tx.common.PaymentFixtures;
import demo.tx.payment.Payment;
import demo.tx.payment.PaymentRepository;
import demo.tx.payment.PaymentStatus;
import demo.tx.support.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционные тесты уровней изоляции PostgreSQL.
 */
class IsolationIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void postgresDoesNotAllowDirtyReadEvenWhenReadUncommittedIsRequested() throws Exception {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("dirty-read", BigDecimal.TEN));
        CountDownLatch updateDone = new CountDownLatch(1);
        CountDownLatch finishWriter = new CountDownLatch(1);
        AtomicReference<String> observedStatus = new AtomicReference<>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> writer = CompletableFuture.runAsync(() -> inTransaction(
                    TransactionDefinition.ISOLATION_READ_COMMITTED,
                    () -> {
                        jdbcTemplate.update("update payments set status = 'RESERVED' where id = ?", payment.getId());
                        updateDone.countDown();
                        await(finishWriter);
                        return null;
                    }
            ), executor);

            CompletableFuture<Void> reader = CompletableFuture.runAsync(() -> {
                await(updateDone);
                observedStatus.set(inTransaction(
                        TransactionDefinition.ISOLATION_READ_UNCOMMITTED,
                        () -> jdbcTemplate.queryForObject(
                                "select status from payments where id = ?",
                                String.class,
                                payment.getId()
                        )
                ));
                finishWriter.countDown();
            }, executor);

            writer.get(10, TimeUnit.SECONDS);
            reader.get(10, TimeUnit.SECONDS);
        }

        assertThat(observedStatus.get()).isEqualTo("NEW");
    }

    @Test
    void readCommittedAllowsNonRepeatableRead() throws Exception {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("read-committed", BigDecimal.TEN));
        CountDownLatch firstReadDone = new CountDownLatch(1);
        CountDownLatch writerDone = new CountDownLatch(1);
        AtomicReference<String> first = new AtomicReference<>();
        AtomicReference<String> second = new AtomicReference<>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> reader = CompletableFuture.runAsync(() -> inTransaction(
                    TransactionDefinition.ISOLATION_READ_COMMITTED,
                    () -> {
                        first.set(readStatus(payment.getId()));
                        firstReadDone.countDown();
                        await(writerDone);
                        second.set(readStatus(payment.getId()));
                        return null;
                    }
            ), executor);

            CompletableFuture<Void> writer = CompletableFuture.runAsync(() -> {
                await(firstReadDone);
                inTransaction(TransactionDefinition.ISOLATION_READ_COMMITTED, () -> {
                    jdbcTemplate.update("update payments set status = 'COMPLETED' where id = ?", payment.getId());
                    return null;
                });
                writerDone.countDown();
            }, executor);

            reader.get(10, TimeUnit.SECONDS);
            writer.get(10, TimeUnit.SECONDS);
        }

        assertThat(first.get()).isEqualTo("NEW");
        assertThat(second.get()).isEqualTo("COMPLETED");
    }

    @Test
    void repeatableReadPreventsNonRepeatableReadOnPostgres() throws Exception {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("repeatable-read", BigDecimal.TEN));
        CountDownLatch firstReadDone = new CountDownLatch(1);
        CountDownLatch writerDone = new CountDownLatch(1);
        AtomicReference<String> first = new AtomicReference<>();
        AtomicReference<String> second = new AtomicReference<>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> reader = CompletableFuture.runAsync(() -> inTransaction(
                    TransactionDefinition.ISOLATION_REPEATABLE_READ,
                    () -> {
                        first.set(readStatus(payment.getId()));
                        firstReadDone.countDown();
                        await(writerDone);
                        second.set(readStatus(payment.getId()));
                        return null;
                    }
            ), executor);

            CompletableFuture<Void> writer = CompletableFuture.runAsync(() -> {
                await(firstReadDone);
                inTransaction(TransactionDefinition.ISOLATION_READ_COMMITTED, () -> {
                    jdbcTemplate.update("update payments set status = 'FAILED' where id = ?", payment.getId());
                    return null;
                });
                writerDone.countDown();
            }, executor);

            reader.get(10, TimeUnit.SECONDS);
            writer.get(10, TimeUnit.SECONDS);
        }

        assertThat(first.get()).isEqualTo("NEW");
        assertThat(second.get()).isEqualTo("NEW");
    }

    @Test
    void readCommittedAllowsPhantomRead() throws Exception {
        CountDownLatch firstReadDone = new CountDownLatch(1);
        CountDownLatch writerDone = new CountDownLatch(1);
        AtomicReference<Long> first = new AtomicReference<>();
        AtomicReference<Long> second = new AtomicReference<>();

        paymentRepository.save(PaymentFixtures.newPayment("phantom-1", BigDecimal.TEN));

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> reader = CompletableFuture.runAsync(() -> inTransaction(
                    TransactionDefinition.ISOLATION_READ_COMMITTED,
                    () -> {
                        first.set(countNewPayments());
                        firstReadDone.countDown();
                        await(writerDone);
                        second.set(countNewPayments());
                        return null;
                    }
            ), executor);

            CompletableFuture<Void> writer = CompletableFuture.runAsync(() -> {
                await(firstReadDone);
                inTransaction(TransactionDefinition.ISOLATION_READ_COMMITTED, () -> {
                    Payment inserted = Payment.newPayment(UUID.randomUUID(), "phantom-2", BigDecimal.valueOf(15));
                    paymentRepository.save(inserted);
                    return null;
                });
                writerDone.countDown();
            }, executor);

            reader.get(10, TimeUnit.SECONDS);
            writer.get(10, TimeUnit.SECONDS);
        }

        assertThat(first.get()).isEqualTo(1L);
        assertThat(second.get()).isEqualTo(2L);
    }

    @Test
    void serializableRejectsOneOfConcurrentConflictingUpdates() throws Exception {
        Payment payment = paymentRepository.save(PaymentFixtures.newPayment("serializable", BigDecimal.TEN));
        CountDownLatch bothRead = new CountDownLatch(2);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<Void> first = CompletableFuture.runAsync(() -> runSerializableUpdate(payment.getId(), bothRead, failure), executor);
            CompletableFuture<Void> second = CompletableFuture.runAsync(() -> runSerializableUpdate(payment.getId(), bothRead, failure), executor);
            CompletableFuture.allOf(first, second).join();
        }

        assertThat(failure.get()).isNotNull();
    }

    private void runSerializableUpdate(UUID paymentId, CountDownLatch bothRead, AtomicReference<Throwable> failure) {
        try {
            inTransaction(TransactionDefinition.ISOLATION_SERIALIZABLE, () -> {
                jdbcTemplate.queryForObject("select status from payments where id = ?", String.class, paymentId);
                bothRead.countDown();
                await(bothRead);
                jdbcTemplate.update("update payments set status = 'COMPLETED' where id = ?", paymentId);
                return null;
            });
        } catch (Throwable throwable) {
            failure.compareAndSet(null, throwable);
        }
    }

    private <T> T inTransaction(int isolation, TxCallable<T> callable) {
        DefaultTransactionDefinition definition = new DefaultTransactionDefinition();
        definition.setIsolationLevel(isolation);
        TransactionTemplate template = new TransactionTemplate(transactionManager, definition);
        return template.execute(status -> callable.call());
    }

    private String readStatus(UUID paymentId) {
        return jdbcTemplate.queryForObject("select status from payments where id = ?", String.class, paymentId);
    }

    private long countNewPayments() {
        return jdbcTemplate.queryForObject("select count(*) from payments where status = 'NEW'", Long.class);
    }

    private void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    @FunctionalInterface
    private interface TxCallable<T> {
        T call();
    }
}
