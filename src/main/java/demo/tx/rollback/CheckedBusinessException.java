package demo.tx.rollback;

/**
 * Checked business exception для демонстрации default rollback rules.
 *
 * <p>По умолчанию Spring не делает rollback по checked exception, если явно не указать
 * {@code rollbackFor}. Это одна из самых частых ловушек у разработчиков.
 */
public class CheckedBusinessException extends Exception {

    public CheckedBusinessException(String message) {
        super(message);
    }
}
