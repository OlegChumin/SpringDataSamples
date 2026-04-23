package demo.tx.payment;

/**
 * Состояния публикации outbox-события.
 */
public enum PublicationStatus {
    NEW,
    PUBLISHED,
    FAILED
}
