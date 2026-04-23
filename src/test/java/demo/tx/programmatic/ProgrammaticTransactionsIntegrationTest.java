package demo.tx.programmatic;

import demo.tx.payment.PaymentRepository;
import demo.tx.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционные тесты программных транзакций.
 */
class ProgrammaticTransactionsIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private ProgrammaticTransactionService programmaticTransactionService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void transactionTemplateCreatesCommittedPayment() {
        var payment = programmaticTransactionService.createWithTemplate("template");
        assertThat(paymentRepository.findById(payment.getId())).isPresent();
    }

    @Test
    void directTransactionManagerUsageAlsoWorks() {
        var payment = programmaticTransactionService.createWithDirectManager("direct");
        assertThat(paymentRepository.findById(payment.getId())).isPresent();
    }
}
