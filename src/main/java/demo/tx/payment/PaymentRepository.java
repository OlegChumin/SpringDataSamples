package demo.tx.payment;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

/**
 * Репозиторий доступа к платежам.
 *
 * <p>Помимо обычных CRUD-операций содержит методы для демонстрации locking и bulk update.
 * Это позволяет показать, где JPA удобна, а где ее нужно использовать осторожно.
 */
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    /**
     * Ищет платеж по идентификатору заказа.
     *
     * @param orderId идентификатор заказа
     * @return платеж, если найден
     */
    Optional<Payment> findByOrderId(String orderId);

    /**
     * Блокирует строку платежа через pessimistic write lock.
     *
     * <p>Фактически для PostgreSQL это приводит к {@code SELECT ... FOR UPDATE}.
     *
     * @param id идентификатор платежа
     * @return найденный платеж
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Демонстрирует bulk update в обход managed entity state.
     *
     * <p>После вызова persistence context может остаться рассинхронизированным с БД.
     *
     * @param id идентификатор платежа
     * @param status новый статус
     * @return количество обновленных строк
     */
    @Modifying
    @Query("update Payment p set p.status = :status where p.id = :id")
    int bulkUpdateStatus(@Param("id") UUID id, @Param("status") PaymentStatus status);
}
