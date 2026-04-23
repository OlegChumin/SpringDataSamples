package demo.tx.clickhouse;

import demo.tx.outbox.OutboxPublisher;
import demo.tx.payment.OutboxEventRepository;
import demo.tx.payment.PaymentAnalyticsEvent;
import demo.tx.payment.PaymentAnalyticsWriter;
import demo.tx.payment.PaymentApplicationService;
import demo.tx.payment.PaymentRepository;
import demo.tx.payment.PublicationStatus;
import demo.tx.support.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Интеграционные тесты раздела PostgreSQL + ClickHouse / eventual consistency.
 */
@Import(ClickHouseConsistencyIntegrationTest.TestWriterConfiguration.class)
class ClickHouseConsistencyIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private NaiveDualWriteService naiveDualWriteService;

    @Autowired
    private PaymentApplicationService paymentApplicationService;

    @Autowired
    private OutboxPublisher outboxPublisher;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private RecordingAnalyticsWriter recordingAnalyticsWriter;

    @Test
    void naiveDualWriteCanLeaveAnalyticsRecordEvenWhenPostgresRolledBack() {
        assertThatThrownBy(() -> naiveDualWriteService.createPaymentAndAnalyticsThenFail("dual-write", BigDecimal.TEN))
                .isInstanceOf(IllegalStateException.class);

        assertThat(paymentRepository.findByOrderId("dual-write")).isEmpty();
        assertThat(recordingAnalyticsWriter.events()).hasSize(1);
    }

    @Test
    void outboxPatternMakesPublicationExplicitAndRetryable() {
        var payment = paymentApplicationService.registerPayment("outbox-order", BigDecimal.TEN);

        assertThat(outboxEventRepository.findAll()).singleElement()
                .extracting("publicationStatus")
                .isEqualTo(PublicationStatus.NEW);

        outboxPublisher.publishPendingEvents();

        assertThat(recordingAnalyticsWriter.events()).hasSize(1);
        assertThat(outboxEventRepository.findAll()).singleElement()
                .extracting("publicationStatus")
                .isEqualTo(PublicationStatus.PUBLISHED);
        assertThat(paymentRepository.findById(payment.getId())).isPresent();
    }

    /**
     * Тестовая конфигурация заменяет реальный ClickHouse writer на in-memory реализацию.
     */
    @TestConfiguration
    static class TestWriterConfiguration {

        @Bean
        @Primary
        RecordingAnalyticsWriter recordingAnalyticsWriter() {
            return new RecordingAnalyticsWriter();
        }

        @Bean
        @Primary
        PaymentAnalyticsWriter paymentAnalyticsWriter(RecordingAnalyticsWriter writer) {
            return writer;
        }
    }

    /**
     * In-memory writer для фиксации факта аналитической записи.
     */
    static class RecordingAnalyticsWriter implements PaymentAnalyticsWriter {

        private final List<PaymentAnalyticsEvent> events = new ArrayList<>();

        @Override
        public void write(PaymentAnalyticsEvent event) {
            events.add(event);
        }

        List<PaymentAnalyticsEvent> events() {
            return List.copyOf(events);
        }
    }
}
