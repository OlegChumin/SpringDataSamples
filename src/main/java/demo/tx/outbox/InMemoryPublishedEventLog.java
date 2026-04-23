package demo.tx.outbox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * In-memory журнал уже опубликованных событий.
 *
 * <p>Нужен для учебной демонстрации идемпотентности: publisher может быть вызван повторно,
 * но аналитическое событие с тем же идентификатором не должно считаться новым.
 */
public class InMemoryPublishedEventLog {

    private final List<UUID> publishedIds = Collections.synchronizedList(new ArrayList<>());

    /**
     * Регистрирует публикацию события.
     *
     * @param eventId идентификатор события
     */
    public void markPublished(UUID eventId) {
        publishedIds.add(eventId);
    }

    /**
     * Возвращает все опубликованные идентификаторы.
     *
     * @return список идентификаторов
     */
    public List<UUID> snapshot() {
        return List.copyOf(publishedIds);
    }
}
