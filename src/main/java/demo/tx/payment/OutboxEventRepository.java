package demo.tx.payment;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Репозиторий outbox-событий.
 */
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Возвращает события, которые еще не были успешно опубликованы.
     *
     * @return список новых и неуспешных событий
     */
    List<OutboxEvent> findByPublicationStatusInOrderByCreatedAtAsc(List<PublicationStatus> statuses);
}
