package demo.tx.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Outbox-событие для надежной публикации изменений после коммита.
 *
 * <p>Это ключевая сущность для раздела про PostgreSQL + ClickHouse. Она показывает корректный
 * подход к eventual consistency: сначала бизнес-изменение и outbox сохраняются в одной
 * транзакции PostgreSQL, а уже потом отдельный publisher доставляет событие во внешнюю систему.
 */
@Entity
@Table(name = "payment_outbox")
public class OutboxEvent {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID paymentId;

    @Column(nullable = false)
    private String orderId;

    @Column(nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PublicationStatus publicationStatus;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private int attempts;

    protected OutboxEvent() {
    }

    private OutboxEvent(UUID id, UUID paymentId, String orderId, String payload) {
        this.id = id;
        this.paymentId = paymentId;
        this.orderId = orderId;
        this.payload = payload;
        this.publicationStatus = PublicationStatus.NEW;
        this.createdAt = Instant.now();
    }

    /**
     * Создает новое outbox-событие.
     *
     * @param payment платеж
     * @param payload полезная нагрузка
     * @return событие для последующей публикации
     */
    public static OutboxEvent newEvent(Payment payment, String payload) {
        return new OutboxEvent(UUID.randomUUID(), payment.getId(), payment.getOrderId(), payload);
    }

    /**
     * Помечает событие как успешно опубликованное.
     */
    public void markPublished() {
        this.publicationStatus = PublicationStatus.PUBLISHED;
        this.attempts++;
    }

    /**
     * Помечает событие как неуспешное, но с учетом выполненной попытки.
     */
    public void markFailedAttempt() {
        this.publicationStatus = PublicationStatus.FAILED;
        this.attempts++;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getPayload() {
        return payload;
    }

    public PublicationStatus getPublicationStatus() {
        return publicationStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public int getAttempts() {
        return attempts;
    }
}
