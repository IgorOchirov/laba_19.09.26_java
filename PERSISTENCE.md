# Практика 29–30. PostgreSQL, JDBC и JPA/Hibernate

Проект Mini Bank переведён с хранения счетов в `Map` на PostgreSQL. База данных
является единственным источником истины: приложение не держит вторую копию
балансов в памяти и не подменяет недоступную БД пустой коллекцией.

Практика выполнена целиком, этапы 1–9:

| Этап | Что сделано | Основные классы |
|------|-------------|-----------------|
| 1 | PostgreSQL, `DataSource`, конфигурация из окружения, health check | `DatabaseConfig`, `DataSourceFactory`, `DatabaseHealthCheck` |
| 2 | Схема с ключами, ограничениями и индексами | `src/main/resources/db/schema.sql` |
| 3 | JDBC-адаптер порта `AccountRepository` | `JdbcAccountRepository`, `AccountSqlMapper` |
| 4 | Постоянные open/deposit/withdraw/close | `JdbcAccountOperations`, `JdbcAccountRepository` |
| 5 | Атомарный перевод одной транзакцией | `JdbcTransferService`, `JdbcAccountLocks` |
| 6 | Журнал успешных операций и история отказов | `JdbcTransactionRepository`, `JdbcTransferAttemptRepository` |
| 7 | JPA/Hibernate-реализация и Dirty Checking | `bank.persistence.jpa.*` |
| 8 | Интеграционные тесты на настоящем PostgreSQL | `JdbcPostgresIntegrationTest`, `JpaPostgresIntegrationTest` |
| 9 | Конкурентные переводы, 5 клиентов, 1000 попыток | `ConcurrentTransferDemo` |

## Сборка и тесты

```bash
mvn -q -DskipTests compile
mvn -q test
```

Тесты используют настоящий PostgreSQL, поднятый библиотекой
`io.zonky.test:embedded-postgres`. Это не H2 и не mock: выполняются реальный
SQL, реальные ограничения схемы, реальные транзакции и блокировки. Docker для
тестов не требуется.

Текущий результат: **321 тест, 0 падений, 0 ошибок**. Из них 11 JDBC- и
5 JPA-интеграционных тестов работают с PostgreSQL.

## Запуск PostgreSQL

### Вариант 1. Docker Compose

```bash
docker compose up -d
```

Compose поднимает `postgres:17` на `127.0.0.1:55432`, создаёт БД `bank` и
применяет `src/main/resources/db/schema.sql` при первой инициализации тома.
Учебные учётные данные: `bank` / `bank`. Пароль можно переопределить переменной
`BANK_DB_PASSWORD`; настоящие секреты в репозиторий не коммитятся.

### Вариант 2. Своя локальная PostgreSQL

Создайте БД и примените схему:

```bash
psql -U postgres -c "CREATE DATABASE bank;"
psql -U postgres -d bank -f src/main/resources/db/schema.sql
```

Затем задайте параметры подключения:

```bash
export BANK_DB_URL=jdbc:postgresql://localhost:5432/bank
export BANK_DB_USER=postgres
export BANK_DB_PASSWORD=your-password
```

Windows PowerShell:

```powershell
$env:BANK_DB_URL="jdbc:postgresql://localhost:5432/bank"
$env:BANK_DB_USER="postgres"
$env:BANK_DB_PASSWORD="your-password"
```

### Переменные окружения

| Переменная | Значение по умолчанию | Назначение |
|------------|------------------------|------------|
| `BANK_DB_URL` | `jdbc:postgresql://localhost:55432/bank` | JDBC URL |
| `BANK_DB_USER` | `bank` | пользователь БД |
| `BANK_DB_PASSWORD` | `bank` | пароль (учебный compose) |
| `BANK_PERSISTENCE` | `jdbc` | режим по умолчанию: `jdbc` или `jpa` |

Эти же значения можно передать системными свойствами `bank.db.url`,
`bank.db.user`, `bank.db.password`. Системные свойства имеют приоритет над
переменными окружения.

## CLI

```bash
java -cp target/classes bank.persistence.app.PersistentBankApplication [jdbc|jpa] <command> [args]
```

Без режима используется `BANK_PERSISTENCE` (по умолчанию `jdbc`).

| Команда | Что делает |
|---------|------------|
| `health` | проверка `SELECT 1`; при недоступной БД явная ошибка |
| `init-schema` | применяет идемпотентный `schema.sql` |
| `reset` | очищает учебные таблицы (только для демо/тестов) |
| `create <number> <owner> <DEBIT\|CREDIT\|SAVINGS> <balance>` | открывает счёт |
| `list` | все счета из БД |
| `find <number>` | один счёт |
| `deposit <number> <amount>` | пополнение |
| `withdraw <number> <amount>` | списание |
| `close <number>` | мягкое закрытие, история сохраняется |
| `transfer <from> <to> <amount>` | атомарный перевод |
| `history [number]` | журнал успешных операций |
| `demo` | сквозной сценарий |
| `concurrent [attempts]` | этап 9, по умолчанию 1000 попыток |
| `dirty <number> <newBalance>` | Dirty Checking, только JPA |
| `info` | количество счетов, журнал, `SUM(balance)` |

Пример:

```bash
java -cp target/classes bank.persistence.app.PersistentBankApplication jdbc init-schema
java -cp target/classes bank.persistence.app.PersistentBankApplication jdbc create 1000000001 "Alice" DEBIT 1000
java -cp target/classes bank.persistence.app.PersistentBankApplication jdbc create 1000000002 "Bob" DEBIT 500
java -cp target/classes bank.persistence.app.PersistentBankApplication jdbc transfer 1000000001 1000000002 100
java -cp target/classes bank.persistence.app.PersistentBankApplication jdbc history 1000000001
java -cp target/classes bank.persistence.app.PersistentBankApplication jpa concurrent 1000
```

## Схема БД

Файл `src/main/resources/db/schema.sql` — единственный источник схемы.
Hibernate настроен на `hbm2ddl.auto=validate` и ничего не создаёт и не меняет.

### `accounts`

- `account_number VARCHAR(20) UNIQUE` — естественный ключ;
- `account_type` — только `DEBIT`, `CREDIT`, `SAVINGS`;
- `balance NUMERIC(19,2)`;
- `credit_limit` и `minimum_balance` заполнены строго по типу счёта;
- `closed BOOLEAN` — закрытие не удаляет строку и историю;
- `version BIGINT` — служебный оптимистический счётчик;
- проверки: номер из 10 цифр, непустой владелец, корректный баланс для типа
  (`DEBIT/SAVINGS >= 0`, `CREDIT >= -credit_limit`).

### `transactions`

Журнал успешных операций.

- `transaction_type`: `DEPOSIT`, `WITHDRAWAL`, `TRANSFER`;
- `status`: `SUCCESS`, `REJECTED`, `ERROR`;
- `amount NUMERIC(19,2) > 0`;
- внешние ключи на `accounts(account_number)`;
- проверка ссылок: у депозита нет отправителя, у снятия нет получателя, у
  перевода есть оба и они различаются.

В журнал попадают только успешные операции. Он пишется в той же транзакции, что
и изменение балансов, поэтому сбой записи журнала откатывает весь перевод.

### `transfer_attempts`

Отклонённые и технически неуспешные попытки перевода.

- `status`: только `REJECTED` или `ERROR`;
- `reason` — текст причины;
- пишется **после** rollback в отдельной транзакции;
- никогда не маскируется под `SUCCESS`.

Так история отказов не смешивается с журналом реальных операций и не теряется
при откате основной транзакции.

Индексы: `accounts(closed)`, `transactions(from_account_number, created_at)`,
`transactions(to_account_number, created_at)`, `transactions(created_at)`,
`transfer_attempts(status)`, `transfer_attempts(created_at)`.

## JDBC-слой

- `JdbcAccountRepository` реализует существующий порт `AccountRepository`,
  поэтому прикладной слой не зависит от JDBC.
- Каждый вызов берёт отдельное соединение из `DataSource` в
  try-with-resources. Общий `Connection` между потоками не используется.
- `PreparedStatement` применяется везде, где есть параметры.
- `SQLException` переводится в `PersistenceException`; отсутствие счёта — это
  `Optional.empty()`, а не ошибка инфраструктуры.
- `AccountSqlMapper` восстанавливает `DebitAccount`, `CreditAccount` и
  `SavingsAccount` с их лимитами, минимальным балансом и признаком закрытия.
- `save()` делает `INSERT ... ON CONFLICT`, `deleteById()` — мягкое закрытие
  (`UPDATE ... SET closed = TRUE`), а не удаление строки.

## Транзакционные переводы (JDBC)

`JdbcTransferService.transfer()`:

1. Проверяет номера, сумму, лимит, блокировку и комиссию.
2. Открывает соединение и выполняет `setAutoCommit(false)`.
3. Блокирует оба счёта одним запросом:
   `SELECT ... WHERE account_number IN (?, ?) ORDER BY account_number FOR UPDATE`.
   Согласованный порядок исключает deadlock при встречных переводах.
4. Проверяет существование и открытость счетов.
5. Списывает сумму и комиссию, обновляет строку и проверяет, что обновлена
   ровно одна строка.
6. Вызывает управляемую точку сбоя `failureInjector.afterDebit(...)`. Именно
   здесь тест имитирует падение после списания, но до зачисления.
7. Зачисляет сумму получателю и снова проверяет row count.
8. Пишет строку журнала в той же транзакции.
9. Делает `commit()`; при любом исключении — `rollback()`.
10. После rollback отдельно записывает попытку в `transfer_attempts`
    (`REJECTED` для бизнес-отказа, `ERROR` для технического сбоя).

`autoCommit` восстанавливается в `finally`, соединение закрывается
try-with-resources. Если БД недоступна, выбрасывается `PersistenceException`,
а не пустой результат.

### Гарантии

- Успешный перевод: оба баланса изменены, журнал содержит ровно одну запись.
- Сбой после списания: оба баланса не изменены, журнал пуст, попытка записана
  как `ERROR`.
- Недостаточно средств / неизвестный получатель / закрытый счёт: балансы не
  изменены, попытка записана как `REJECTED`.
- Сбой вставки в журнал: перевод полностью откатывается.

## JPA/Hibernate

- `persistence.xml` описывает unit `bankPU` с `transaction-type="RESOURCE_LOCAL"`.
- `JpaEntityManagerFactory` подставляет URL, пользователя и пароль из
  `DatabaseConfig`, оставляя `hbm2ddl.auto=validate`.
- На каждый сценарий создаётся свой `EntityManager`; он не живёт между
  потоками и закрывается в `finally`.
- `JpaAccountRepository` читает и сохраняет через `EntityManager`; исключения
  транзакции откатываются через `JpaAccountRepository.rollback(...)`.
- `demonstrateDirtyChecking()` меняет управляемую сущность без явного
  `UPDATE`: Hibernate сам выполняет `UPDATE` при commit. Свежее чтение из БД
  подтверждает изменение.
- `JpaTransferService` выполняет перевод одной JPA-транзакцией: балансы и
  журнал коммитятся вместе. Счета блокируются `PESSIMISTIC_WRITE` с
  сортировкой по номеру. При сбое — rollback и запись попытки отдельно.

JPA и JDBC работают с одной и той же схемой `schema.sql`; это проверяется
интеграционным тестом, который создаёт счёт через JDBC и читает его через JPA
и наоборот.

## Этап 9: конкурентность

`ConcurrentTransferDemo`:

- 5 клиентов, каждый в своём потоке;
- 1000 попыток перевода по умолчанию;
- каждый клиент использует отдельные соединения и транзакции;
- общий `Connection`/`EntityManager` не применяется;
- строки блокируются `SELECT ... FOR UPDATE` в порядке `account_number`;
- deadlock-и обрабатываются как обычные ошибки PostgreSQL: транзакция
  откатывается, попытка фиксируется, demo продолжает работу;
- инвариант проверяется SQL-запросом `SELECT COALESCE(SUM(balance), 0)`;
- дополнительно проверяется, что баланс не стал отрицательным у debit/savings.

`synchronized` здесь недостаточен: он защищает только объекты внутри одной JVM.
Два экземпляра приложения или два разных процесса работают с одной БД, и
согласованность должна обеспечиваться блокировками строк в PostgreSQL, а не
монитором Java.

## Тесты

### JDBC (`JdbcPostgresIntegrationTest`)

1. CRUD и мягкое закрытие с сохранением истории.
2. Отсутствующий счёт — `Optional.empty()`, не ошибка инфраструктуры.
3. Ограничения БД: дубликат номера, отрицательный баланс, баланс сверх
   кредитного лимита.
4. Деньги хранятся с масштабом 2 (`10.556` → `10.56`).
5. Успешный перевод и одна запись журнала.
6. Инъекция сбоя после списания: откат балансов и журнала.
7. Сбой вставки в журнал: откат перевода.
8. Недостаточно средств и неизвестный получатель.
9. Закрытый счёт не может отправлять и получать.
10. Журнал фильтруется по счёту.
11. 5 клиентов × 1000 попыток: `SUM` сохраняется, ошибок нет.

### JPA (`JpaPostgresIntegrationTest`)

1. CRUD, deposit/withdraw, мягкое закрытие, Dirty Checking.
2. Успешный перевод одной JPA-транзакцией.
3. Rollback при инъекции сбоя.
4. Недостаточно средств без частичных изменений.
5. Совместимость JDBC и JPA на одной схеме.

Для каждого теста таблицы очищаются через `TRUNCATE ... RESTART IDENTITY
CASCADE`, поэтому тесты детерминированы.

## Ограничения и осознанные решения

- **Доменные балансы остаются `double`.** Это сохраняет совместимость с 296
  существующими тестами и прежним доменным API. На границе с БД все деньги
  конвертируются в `BigDecimal` и хранятся в `NUMERIC(19,2)` с округлением
  `HALF_UP`. Для учебного проекта этого достаточно; в production домен стоило
  бы перевести на `BigDecimal` или целые копейки.
- **`PGSimpleDataSource` — не пул соединений.** Каждый вызов открывает
  соединение. Так проще показать отсутствие общего `Connection`; в production
  нужен HikariCP или другой пул.
- **Схема управляется вручную.** Hibernate только валидирует её. Миграции
  (Flyway/Liquibase) не подключены, потому что задание требует `schema.sql`.
- **`transfer_attempts` пишется после отката.** Это отдельная транзакция, чтобы
  аудит отказа пережил rollback основной операции.
- **`reset` и тестовый `TRUNCATE` опасны для реальной БД.** Они предназначены
  только для демонстрации и интеграционных тестов.
- **Встроенный PostgreSQL в тестах** поднимает реальный сервер, но версия
  бинарников зависит от `embedded-postgres` (2.0.7 → PostgreSQL 14.x).
  Production/compose использует PostgreSQL 17; SQL-совместимость проверяется
  схемой и стандартными запросами.

## Ответы для защиты

**Почему не `Map`?**
`Map` теряет данные при перезапуске, не даёт транзакций, ограничений и
блокировок, а также не работает между экземплярами приложения. PostgreSQL —
единственный источник истины.

**Почему `NUMERIC(19,2)`, а не `double` в БД?**
Двоичная плавающая точка не представляет денежные значения точно. `NUMERIC`
даёт фиксированную точность и корректное округление.

**Что произойдёт при сбое после списания?**
Исключение перехватывается, выполняется `rollback()`, поэтому списание не
фиксируется. Попытка отдельно записывается в `transfer_attempts`.

**Зачем `SELECT ... FOR UPDATE`?**
Он блокирует строки счетов до commit. Без него два конкурентных перевода
могли бы прочитать один баланс и потерять обновление.

**Почему порядок блокировки важен?**
Если один перевод блокирует A затем B, а встречный — B затем A, возникает
deadlock. Сортировка по `account_number` делает порядок одинаковым.

**Почему `synchronized` недостаточно?**
Он действует только внутри одной JVM. Два процесса или два сервера не видят
мониторы друг друга, поэтому нужна блокировка на уровне БД.

**Где граница транзакции перевода?**
Весь сценарий: блокировка, списание, зачисление, запись журнала. Всё
выполняется на одном соединении и коммитится один раз.

**Что делает JPA Dirty Checking?**
При изменении управляемой сущности Hibernate сравнивает её состояние со
снимком и сам генерирует `UPDATE` при flush/commit; явный вызов `save()` не
обязателен.

**Почему `hbm2ddl.auto=validate`?**
`create`/`update` могут незаметно изменить или удалить управляемую схему.
Схема должна быть явной и версионируемой; Hibernate лишь проверяет соответствие.
