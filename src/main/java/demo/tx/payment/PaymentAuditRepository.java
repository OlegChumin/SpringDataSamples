package demo.tx.payment;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Репозиторий аудита платежей.
 */
public interface PaymentAuditRepository extends JpaRepository<PaymentAuditRecord, Long> {

    /**
     * Возвращает все записи аудита для конкретного платежа.
     *
     * @param paymentId идентификатор платежа
     * @return список записей
     */
    @Query("select a from PaymentAuditRecord a where a.payment.id = :paymentId order by a.id")
    List<PaymentAuditRecord> findAllByPaymentId(@Param("paymentId") UUID paymentId);
}
