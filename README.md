# Учебный проект по транзакциям в Spring Boot 3 / Java 21

Этот репозиторий собран как учебная лаборатория по транзакциям, а не как CRUD-шаблон.  
Цель проекта: на живых, воспроизводимых и честно объясненных примерах показать, как реально работают транзакции в Spring, JPA/Hibernate, PostgreSQL и почему с ClickHouse ожидания должны быть совсем другими.

## 1. Подробный план проекта

### 1.1. Структура пакетов

- `demo.tx.basics`  
  База: JDBC transaction, autocommit, `@Transactional`, `TransactionTemplate`, `PlatformTransactionManager`.
- `demo.tx.proxy`  
  Proxy-based transaction management, self-invocation, private/final методы.
- `demo.tx.propagation`  
  `REQUIRED`, `REQUIRES_NEW`, `SUPPORTS`, `MANDATORY`, `NEVER`, `NOT_SUPPORTED`, `NESTED`.
- `demo.tx.isolation`  
  Уровни изоляции PostgreSQL и конкурентные сценарии чтения/записи.
- `demo.tx.rollback`  
  rollback rules, checked/runtime exceptions, rollback-only, `UnexpectedRollbackException`.
- `demo.tx.jpa`  
  dirty checking, flush vs commit, persistence context, first-level cache, lazy loading, bulk update, readOnly.
- `demo.tx.postgres`  
  row-level locking, `SELECT FOR UPDATE`, optimistic/pessimistic locking, deadlock, retry, long-running transaction.
- `demo.tx.clickhouse`  
  честные ограничения ClickHouse, dual-write антипример, отсутствие общей ACID-транзакции.
- `demo.tx.outbox`  
  outbox pattern, retry, идемпотентность, eventual consistency.
- `demo.tx.events`  
  `@TransactionalEventListener`: `BEFORE_COMMIT`, `AFTER_COMMIT`, `AFTER_ROLLBACK`, `AFTER_COMPLETION`.
- `demo.tx.programmatic`  
  `TransactionTemplate`, прямой `PlatformTransactionManager`.
- `demo.tx.antipatterns`  
  каталог плохих примеров и исправленных вариантов.
- `demo.tx.payment`  
  доменная модель: платеж, аудит, outbox, аналитическое событие.
- `demo.tx.common`  
  вспомогательные утилиты, в том числе логирование транзакционного контекста.
- `demo.tx.config`  
  инфраструктурная конфигурация, отдельный JDBC transaction manager для `NESTED`, настройки ClickHouse.

### 1.2. Список основных классов

- `TransactionStudyApplication`  
  точка входа приложения.
- `TxLog`  
  пишет в лог активность транзакции, read-only флаг, имя транзакции и JDBC connection boundary.
- `Payment`, `PaymentAuditRecord`, `OutboxEvent`  
  доменная модель OLTP-контура.
- `PaymentApplicationService`  
  хороший orchestration service, где сервисный слой является транзакционной границей.
- `TransactionBasicsService`  
  сравнение `@Transactional`, `TransactionTemplate` и autocommit/JDBC.
- `ProxyExposureService`  
  self-invocation, private/final методы, зависимость от proxy.
- `PropagationProbeService`, `PropagationScenarioService`, `NestedJdbcScenarioService`  
  propagation-режимы, включая честный `NESTED` через savepoint.
- `RollbackProbeService`, `RollbackScenarioService`  
  runtime/checked rollback и `UnexpectedRollbackException`.
- `JpaTransactionLabService`  
  лаборатория по JPA/Hibernate нюансам.
- `PostgresTransactionPatternsService`  
  блокировки, долгие транзакции, внешний вызов внутри транзакции, retry.
- `NaiveDualWriteService`  
  плохой dual-write PostgreSQL + ClickHouse.
- `OutboxPublisher`  
  правильный eventual consistency flow.
- `PaymentLifecycleListener`, `TransactionalEventScenarioService`  
  транзакционные event listeners.
- `ProgrammaticTransactionService`  
  programmatic transaction management.
- `AntiPatternReferenceService`  
  карта антипримеров и исправленных сценариев.

### 1.3. Список сценариев

- База транзакций:
  - `@Transactional` vs `TransactionTemplate`
  - autocommit вне Spring-managed транзакции
  - роль `PlatformTransactionManager`
- Proxy / AOP:
  - self-invocation ломает ожидания
  - private метод с `@Transactional` не перехватывается
  - final метод не проксируется как ожидают
- Propagation:
  - `REQUIRED` участвует в existing transaction
  - `REQUIRES_NEW` коммитит независимо
  - `SUPPORTS` без внешней транзакции не создает новую
  - `MANDATORY` валится без существующей транзакции
  - `NEVER` валится внутри существующей транзакции
  - `NOT_SUPPORTED` временно выходит из транзакции
  - `NESTED` через JDBC savepoint
- Isolation:
  - PostgreSQL не дает грязное чтение даже при `READ_UNCOMMITTED`
  - `READ_COMMITTED` допускает non-repeatable read
  - `READ_COMMITTED` допускает phantom read
  - `REPEATABLE_READ` предотвращает non-repeatable read
  - `SERIALIZABLE` может завершить один из конфликтующих апдейтов ошибкой сериализации
- Rollback:
  - rollback по `RuntimeException`
  - отсутствие rollback по checked exception по умолчанию
  - `rollbackFor`
  - `setRollbackOnly`
  - `UnexpectedRollbackException`
- JPA/Hibernate:
  - dirty checking
  - flush без commit
  - persistence context и first-level cache
  - lazy loading и `LazyInitializationException`
  - bulk update и stale persistence context
  - `readOnly=true` как hint, а не как гарантия
- PostgreSQL:
  - pessimistic lock / `SELECT FOR UPDATE`
  - optimistic locking через `@Version`
  - deadlock
  - вред длинной транзакции
  - почему внешний HTTP-вызов нельзя тянуть внутрь долгой транзакции
  - retry на transient failure
- ClickHouse / outbox:
  - dual-write антипример
  - отсутствие общей транзакции PostgreSQL + ClickHouse
  - eventual consistency
  - outbox
  - retry и идемпотентность публикации
- Events:
  - `BEFORE_COMMIT`
  - `AFTER_COMMIT`
  - `AFTER_ROLLBACK`
  - `AFTER_COMPLETION`
  - отсутствие вызова listener-а вне транзакции

### 1.4. Список тестов

- `ProxyAndSelfInvocationIntegrationTest`
- `PropagationIntegrationTest`
- `RollbackIntegrationTest`
- `JpaTransactionLabIntegrationTest`
- `TransactionalEventsIntegrationTest`
- `ProgrammaticTransactionsIntegrationTest`
- `ClickHouseConsistencyIntegrationTest`
- `IsolationIntegrationTest`
- `PostgresLockingIntegrationTest`

Каждый тест сделан так, чтобы демонстрировать либо корректное поведение, либо опасный сценарий, а не только happy path.

## 2. Теоретическая часть

### 2.1. Что такое транзакция

Транзакция — это логическая единица работы с данными, которая должна быть выполнена целиком или не выполнена совсем.

### 2.2. ACID

| Свойство | Смысл |
|---|---|
| Atomicity | либо все изменения фиксируются, либо все откатываются |
| Consistency | после завершения транзакции инварианты системы остаются валидными |
| Isolation | параллельные транзакции не должны разрушать корректность друг друга |
| Durability | после commit данные переживают сбой процесса |

### 2.3. Границы транзакции

Самая практическая мысль проекта: транзакция должна жить вокруг короткого, предсказуемого блока работы с OLTP-БД.  
Чем шире граница, тем выше риск:

- долгих удержаний соединения;
- долгих блокировок;
- дедлоков;
- рассинхрона с внешними системами;
- неожиданных rollback-only эффектов.

### 2.4. JDBC transaction vs Spring transaction abstraction

JDBC знает только про `Connection`, `setAutoCommit(false)`, `commit()`, `rollback()`.  
Spring строит поверх этого abstraction:

- ищет transaction manager;
- привязывает ресурсы к текущему потоку;
- решает, создавать новую транзакцию или участвовать в existing transaction;
- применяет rollback rules;
- делает suspend/resume для propagation semantics.

### 2.5. Роль `PlatformTransactionManager`

`PlatformTransactionManager` — ядро транзакционного механизма Spring.  
Именно он:

- начинает транзакцию;
- коммитит;
- откатывает;
- умеет работать с propagation;
- выступает backend-реализацией для `@Transactional` и `TransactionTemplate`.

### 2.6. Как `@Transactional` превращается в реальное управление транзакцией

Упрощенно цепочка такая:

1. Spring создает proxy вокруг бина.
2. При вызове метода через proxy срабатывает transaction interceptor.
3. Interceptor читает метаданные `@Transactional`.
4. Через `PlatformTransactionManager` создается либо подхватывается существующая транзакция.
5. Выполняется целевой метод.
6. Если метод завершился нормально, interceptor пытается commit.
7. Если прилетело подходящее исключение, interceptor делает rollback.

## 3. Как работает `@Transactional` в Spring

### 3.1. Почему важен proxy mechanism

`@Transactional` обычно работает через Spring AOP proxy.  
Следствие: аннотация имеет эффект только когда вызов прошел через proxy.

### 3.2. Почему self-invocation ломает ожидания

Когда один метод класса вызывает другой через `this.innerMethod()`, вызов идет напрямую, interceptor не срабатывает, транзакция не создается.

См.:

- `demo.tx.proxy.ProxyExposureService#selfInvocationBreaksTransactional`
- `demo.tx.proxy.ProxyExposureService#selfInvocationViaProxyWorks`

### 3.3. private/final методы

- `private`-метод не участвует в proxy interception.
- `final`-метод нельзя переопределить в CGLIB proxy, поэтому ожидания тоже ломаются.

### 3.4. JDK proxy vs CGLIB

| Механизм | Что проксируется | Что важно для транзакций |
|---|---|---|
| JDK proxy | интерфейс | работает только при вызове через интерфейс |
| CGLIB | класс | не может корректно перехватывать `final` методы |

## 4. Propagation modes

| Режим | Простое объяснение | Где смотреть |
|---|---|---|
| `REQUIRED` | использовать существующую транзакцию или создать новую | `PropagationProbeService#required` |
| `REQUIRES_NEW` | всегда отдельная транзакция | `PropagationProbeService#requiresNew` |
| `SUPPORTS` | если транзакция есть, участвовать, иначе работать без нее | `PropagationProbeService#supports` |
| `MANDATORY` | без уже существующей транзакции работать нельзя | `PropagationProbeService#mandatory` |
| `NEVER` | работать можно только вне транзакции | `PropagationProbeService#never` |
| `NOT_SUPPORTED` | если транзакция была, временно приостановить ее | `PropagationProbeService#notSupported` |
| `NESTED` | savepoint внутри внешней транзакции | `NestedJdbcScenarioService` |

### Практические замечания

- `REQUIRES_NEW` удобен для независимого аудита, но им легко злоупотребить.
- `SUPPORTS` опасен, когда команда думает, что метод всегда транзакционный.
- `MANDATORY` хорош для низкоуровневых write-операций, которым нельзя жить без outer transaction.
- `NOT_SUPPORTED` полезен для тяжелого чтения или внешнего вызова, который нельзя выполнять под блокировками.
- `NESTED` нужно понимать очень аккуратно: в проекте он показан честно через JDBC savepoint, а не как "магия JPA".

## 5. Isolation levels и PostgreSQL

| Isolation | Что обещает теория | Что реально в PostgreSQL |
|---|---|---|
| `READ_UNCOMMITTED` | допускает dirty read | PostgreSQL фактически ведет себя как `READ_COMMITTED` |
| `READ_COMMITTED` | видим только committed данные | допускает non-repeatable read и phantom read |
| `REPEATABLE_READ` | повторное чтение видит один snapshot | в PostgreSQL близок к snapshot isolation, dirty/non-repeatable/обычный phantom не проявляются как в слабых БД |
| `SERIALIZABLE` | максимально строгая семантика | может завершить одну транзакцию serialization failure |

Важно: проект не симулирует ложный dirty read для PostgreSQL, а прямо показывает, что его там нет.

## 6. Rollback rules

| Сценарий | Поведение по умолчанию | Где смотреть |
|---|---|---|
| `RuntimeException` | rollback | `RollbackProbeService#rollbackOnRuntimeException` |
| checked exception | commit, если не настроить иное | `RollbackProbeService#noRollbackOnCheckedException` |
| `rollbackFor` | rollback по указанному checked exception | `RollbackProbeService#rollbackForCheckedException` |
| `setRollbackOnly` | commit невозможен, транзакция откатится | `RollbackProbeService#markRollbackOnly` |
| inner rollback-only + outer commit expectation | `UnexpectedRollbackException` | `RollbackScenarioService#outerThinksEverythingIsFine` |

## 7. JPA / Hibernate нюансы

### 7.1. Dirty checking

Сущность меняется в памяти, SQL уходит при flush/commit.

### 7.2. Flush vs commit

`flush()` отправляет SQL в БД, но это еще не commit.  
Поэтому `flushThenRollback()` в проекте сначала делает SQL, а потом откатывает транзакцию, и запись в итоге не остается.

### 7.3. Persistence context и first-level cache

Повторный `findById()` внутри одной транзакции может вернуть тот же объект по ссылке.

### 7.4. Lazy loading

Если открыть lazy-отношение после выхода из транзакции при `open-in-view=false`, будет `LazyInitializationException`.

### 7.5. Bulk update

Bulk update обходит managed state в persistence context.  
Поэтому после него текущий загруженный объект может остаться stale, пока контекст не очистят.

### 7.6. `readOnly=true`

Это hint и оптимизация, а не железный запрет на запись.  
В проекте это показано через JDBC update внутри read-only транзакции.

## 8. PostgreSQL-specific production lessons

- Используйте pessimistic locking только там, где действительно нужен контроль конкурентной модификации.
- Используйте optimistic locking через `@Version`, если конфликт редок и лучше падать с retry.
- Делайте retry только на transient failure: deadlock, serialization failure и похожие ошибки.
- Не держите транзакцию открытой во время внешнего HTTP/API вызова.
- Долгие транзакции вредны: они дольше удерживают row locks, соединение и snapshot.

## 9. Почему с ClickHouse все иначе

ClickHouse в этом проекте показан честно как аналитическое хранилище, а не как OLTP-БД с теми же гарантиями, что у PostgreSQL.

### Главное

- `@Transactional` в Spring не создает единую ACID-транзакцию между PostgreSQL и ClickHouse.
- Запись в PostgreSQL и запись в ClickHouse в одном методе не становятся "надежно одной операцией".
- Это не 2PC и не XA по факту.
- Наивный dual-write приводит к рассинхрону.

### Что нельзя считать настоящей ACID-транзакцией для ClickHouse

- `@Transactional` метод, который внутри пишет и в JPA/PostgreSQL, и в ClickHouse JDBC.
- "Логическая операция", в которой PostgreSQL commit и ClickHouse insert происходят подряд без outbox/retry/reconciliation.
- Любой сценарий, где команда ожидает atomically-all-or-nothing между OLTP и аналитикой без специального распределенного протокола.

### Почему 2PC обычно не то решение, которое хочется тащить в проект

- сложно в эксплуатации;
- плохо сочетается с аналитическим контуром;
- увеличивает latency и операционную хрупкость;
- часто избыточен там, где проще и надежнее eventual consistency + idempotency + reconciliation.

## 10. Плохие примеры / антипаттерны

| Антипаттерн | Почему плохой | Исправление |
|---|---|---|
| `@Transactional` на private методе | proxy не перехватит вызов | вынести границу в public-метод, вызываемый через proxy |
| self-invocation | interceptor не вызывается | отдельный бин или self-proxy |
| внешний HTTP-вызов внутри транзакции | долгие блокировки и соединение занято дольше | вызвать внешний сервис до короткой транзакции |
| direct dual-write PostgreSQL + ClickHouse | нет общей ACID-гарантии | outbox + eventual consistency |
| чрезмерный `REQUIRES_NEW` | фрагментация консистентности, неожиданные частичные commit | использовать осознанно только для реально независимых действий |
| скрытый rollback-only | внешний слой думает, что commit пройдет | не проглатывать ошибку бесследно, явно проектировать контракт |
| bulk update без очистки persistence context | stale entity state | `clear()` / повторная загрузка |
| `readOnly=true` как “запрет на write” | это не security boundary | не полагаться на него как на защиту |
| whole-service `@Transactional` | слишком широкая граница | короткие, понятные orchestration methods |

Сводная карта антипримеров: `demo.tx.antipatterns.AntiPatternReferenceService`.

## 11. Правильные паттерны

- сервисный слой как транзакционная граница;
- orchestration service сверху, доменные и инфраструктурные сервисы снизу;
- короткие транзакции;
- outbox pattern;
- retry только на подходящие transient errors;
- идемпотентность публикации;
- explicit locking там, где это оправдано;
- разделение OLTP и аналитической записи;
- post-commit actions через `@TransactionalEventListener(AFTER_COMMIT)` и/или outbox;
- осторожное отношение к AFTER_COMMIT, если действие критично и требует гарантированной доставки.

## 12. `@TransactionalEventListener`

### Фазы

| Фаза | Когда вызывается |
|---|---|
| `BEFORE_COMMIT` | перед commit |
| `AFTER_COMMIT` | только после успешного commit |
| `AFTER_ROLLBACK` | только после rollback |
| `AFTER_COMPLETION` | после завершения транзакции в любом исходе |

### Важные выводы

- `AFTER_COMMIT` не сработает при rollback.
- listener по умолчанию не вызывается вообще, если события были опубликованы вне транзакции.
- это не то же самое, что просто вызвать метод внутри транзакции.

## 13. Programmatic transactions

Когда `TransactionTemplate` или прямой `PlatformTransactionManager` полезнее, чем `@Transactional`:

- нужно открыть несколько независимых транзакционных блоков в одном методе;
- параметры транзакции выбираются динамически;
- нужно явно контролировать commit/rollback без AOP.

См. `demo.tx.programmatic.ProgrammaticTransactionService`.

## 14. Как запускать

### 14.1. Только PostgreSQL сценарии

1. Поднять PostgreSQL:

```bash
docker compose up postgres -d
```

2. Запустить приложение:

```bash
./gradlew bootRun
```

### 14.2. PostgreSQL + ClickHouse сценарии

1. Поднять оба сервиса:

```bash
docker compose up -d
```

2. Запустить приложение с ClickHouse-профилем:

```bash
./gradlew bootRun --args='--spring.profiles.active=clickhouse'
```

### 14.3. Тесты

```bash
./gradlew test
```

Интеграционные тесты используют Testcontainers и требуют Docker.  
Если Docker недоступен, тесты будут пропущены через `@Testcontainers(disabledWithoutDocker = true)`.

## 15. Что смотреть в первую очередь

### PostgreSQL / locking / retry

- `demo.tx.postgres.PostgresTransactionPatternsService`
- `demo.tx.postgres.PostgresLockingIntegrationTest`

### Propagation

- `demo.tx.propagation.PropagationProbeService`
- `demo.tx.propagation.PropagationScenarioService`
- `demo.tx.propagation.NestedJdbcScenarioService`
- `demo.tx.propagation.PropagationIntegrationTest`

### Isolation

- `demo.tx.isolation.IsolationIntegrationTest`

### Proxy / self-invocation

- `demo.tx.proxy.ProxyExposureService`
- `demo.tx.proxy.ProxyAndSelfInvocationIntegrationTest`

### JPA / flush / lazy / bulk update

- `demo.tx.jpa.JpaTransactionLabService`
- `demo.tx.jpa.JpaTransactionLabIntegrationTest`

### Rollback

- `demo.tx.rollback.RollbackProbeService`
- `demo.tx.rollback.RollbackScenarioService`
- `demo.tx.rollback.RollbackIntegrationTest`

### ClickHouse / eventual consistency / outbox

- `demo.tx.clickhouse.NaiveDualWriteService`
- `demo.tx.outbox.OutboxPublisher`
- `demo.tx.clickhouse.ClickHouseConsistencyIntegrationTest`

## 16. Что чаще всего спрашивают на собеседовании по транзакциям в Spring

1. Почему `@Transactional` не работает при self-invocation?
2. Почему private/final методы с `@Transactional` ведут себя не так, как ожидают?
3. Когда нужен `REQUIRES_NEW`, а когда он опасен?
4. Чем `flush()` отличается от `commit()`?
5. Почему checked exception не откатывает транзакцию по умолчанию?
6. Что такое `UnexpectedRollbackException`?
7. Что делает `readOnly=true`, а чего не гарантирует?
8. Чем optimistic locking отличается от pessimistic locking?
9. Почему нельзя держать внешний HTTP-вызов внутри длинной транзакции?
10. Почему запись в PostgreSQL и ClickHouse нельзя наивно завернуть в один `@Transactional`?

## 17. Почему PostgreSQL и ClickHouse нельзя наивно завернуть в одну транзакцию

Потому что у вас не один ресурс и не один transaction manager.

`@Transactional` в приложении управляет локальной транзакцией PostgreSQL.  
Когда вы отдельно пишете в ClickHouse:

- открывается другой ресурс;
- действуют другие гарантии;
- нет общего atomic commit;
- rollback PostgreSQL не откатывает уже отправленную аналитическую запись.

Правильный подход для типового backend production-сценария:

1. Зафиксировать бизнес-изменение в PostgreSQL.
2. В той же транзакции записать outbox.
3. После commit или отдельным publisher-ом доставить событие в аналитику.
4. Делать retry и reconciliation.
5. Проектировать идемпотентность.

## 18. Примеры ожидаемых логов

### 18.1. Обычный `@Transactional`

```text
TRACE o.s.t.i.TransactionInterceptor : Getting transaction for [demo.tx.payment.PaymentApplicationService.registerPayment]
INFO  demo.tx.common.TxLog           : [payment-app] start registerPayment | txActive=true ...
INFO  demo.tx.common.TxLog           : [payment-app] before commit registerPayment | txActive=true ...
TRACE o.s.t.i.TransactionInterceptor : Completing transaction for [demo.tx.payment.PaymentApplicationService.registerPayment]
```

### 18.2. `REQUIRES_NEW`

```text
TRACE ... : Suspending current transaction
TRACE ... : Getting transaction for [demo.tx.propagation.PropagationProbeService.requiresNew]
INFO  ... : [propagation] requiresNew | txActive=true ...
TRACE ... : Completing transaction for [demo.tx.propagation.PropagationProbeService.requiresNew]
TRACE ... : Resuming suspended transaction
```

### 18.3. rollback

```text
TRACE ... : Getting transaction for [demo.tx.rollback.RollbackProbeService.rollbackOnRuntimeException]
INFO  ... : [rollback] before runtime exception | txActive=true ...
TRACE ... : Completing transaction for [demo.tx.rollback.RollbackProbeService.rollbackOnRuntimeException] after exception
```

### 18.4. `NOT_SUPPORTED`

```text
TRACE ... : Suspending current transaction
INFO  ... : [propagation] notSupported | txActive=false ...
TRACE ... : Resuming suspended transaction after completion of inner invocation
```

## 19. Краткая карта по репозиторию

- Базовая доменная модель: `src/main/java/demo/tx/payment`
- Теоретические сценарии: `src/main/java/demo/tx/{basics,proxy,propagation,rollback,jpa,isolation}`
- PostgreSQL-практика: `src/main/java/demo/tx/postgres`
- ClickHouse / outbox: `src/main/java/demo/tx/{clickhouse,outbox}`
- Транзакционные события: `src/main/java/demo/tx/events`
- Programmatic transactions: `src/main/java/demo/tx/programmatic`
- Антипаттерны: `src/main/java/demo/tx/antipatterns`
- Интеграционные тесты: `src/test/java/demo/tx`

## 20. Итог

Это не "hello world CRUD", а учебный репозиторий для глубокого разбора:

- как Spring реально управляет транзакциями;
- где proxy-based подход ограничен;
- как ведут себя propagation / isolation режимы;
- какие production-ошибки встречаются чаще всего;
- почему PostgreSQL и ClickHouse нельзя трактовать одинаково;
- как проектировать сервисный слой так, чтобы транзакции были предсказуемыми и безопасными.
