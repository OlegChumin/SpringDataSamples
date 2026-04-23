package demo.tx.payment;

/**
 * Статусы жизненного цикла платежной операции.
 *
 * <p>Статусы подобраны так, чтобы на них было удобно демонстрировать транзакционные переходы,
 * optimistic locking, outbox-публикацию и аналитическую проекцию.
 */
public enum PaymentStatus {
    NEW,
    RESERVED,
    COMPLETED,
    FAILED
}
