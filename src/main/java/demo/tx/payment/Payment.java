package demo.tx.payment;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Платежная операция в OLTP-контуре PostgreSQL.
 *
 * <p>Эта сущность намеренно не игрушечная: у нее есть бизнес-идентификатор заказа, сумма,
 * статус, optimistic locking через {@link Version} и связанный аудит.
 *
 * <p>На ней в проекте демонстрируются:
 *
 * <ul>
 *     <li>границы транзакции сервисного слоя;</li>
 *     <li>dirty checking и flush/commit;</li>
 *     <li>lazy loading;</li>
 *     <li>optimistic и pessimistic locking;</li>
 *     <li>lost update и конкурирующие изменения.</li>
 * </ul>
 */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String orderId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Version
    private long version;

    @Column(nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "payment", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PaymentAuditRecord> audits = new ArrayList<>();

    protected Payment() {
    }

    private Payment(UUID id, String orderId, BigDecimal amount) {
        this.id = id;
        this.orderId = orderId;
        this.amount = amount;
        this.status = PaymentStatus.NEW;
        this.createdAt = Instant.now();
    }

    /**
     * Создает новый платеж в статусе {@code NEW}.
     *
     * @param id идентификатор платежа
     * @param orderId идентификатор заказа
     * @param amount сумма
     * @return новый платеж
     */
    public static Payment newPayment(UUID id, String orderId, BigDecimal amount) {
        return new Payment(id, orderId, amount);
    }

    /**
     * Переводит платеж в статус {@code RESERVED}.
     *
     * <p>Изменение делается как обычная модификация управляемой JPA-сущности. Благодаря
     * dirty checking SQL-обновление уйдет в БД не в момент вызова метода, а при flush/commit.
     */
    public void reserve() {
        this.status = PaymentStatus.RESERVED;
    }

    /**
     * Переводит платеж в статус {@code COMPLETED}.
     */
    public void complete() {
        this.status = PaymentStatus.COMPLETED;
    }

    /**
     * Переводит платеж в статус {@code FAILED}.
     */
    public void fail() {
        this.status = PaymentStatus.FAILED;
    }

    /**
     * Добавляет запись в аудит и связывает ее с платежом.
     *
     * @param message текст аудита
     */
    public void addAudit(String message) {
        audits.add(new PaymentAuditRecord(this, message));
    }

    public UUID getId() {
        return id;
    }

    public String getOrderId() {
        return orderId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<PaymentAuditRecord> getAudits() {
        return audits;
    }
}
