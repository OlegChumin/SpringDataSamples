package demo.tx.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Аудит изменений платежной операции.
 *
 * <p>Аудит здесь нужен не только как реалистичная часть домена, но и как удобный маркер
 * для propagation-сценариев. По количеству записей в этой таблице легко понять, что было
 * закоммичено в основной транзакции, что было сохранено через {@code REQUIRES_NEW},
 * а что откатилось.
 */
@Entity
@Table(name = "payment_audit")
public class PaymentAuditRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(nullable = false)
    private String message;

    @Column(nullable = false)
    private Instant createdAt;

    protected PaymentAuditRecord() {
    }

    /**
     * Создает запись аудита.
     *
     * @param payment связанный платеж
     * @param message текст аудита
     */
    public PaymentAuditRecord(Payment payment, String message) {
        this.payment = payment;
        this.message = message;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Payment getPayment() {
        return payment;
    }

    public String getMessage() {
        return message;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
