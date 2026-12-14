# Практика 27–28. Конкурентный банк 2.0: диспетчер заявок и пулы потоков

Продолжение проекта «Многопоточный симулятор банка». Логика атомарного
перевода осталась в потокобезопасном `bank.concurrent.ConcurrentBank`, а новый
слой `bank.concurrent.pool` отвечает за приём заявок, исполнение в пулах,
сбор результатов, мониторинг и корректное завершение.

## Как запускать

```bash
mvn -q test
mvn -q -DskipTests compile
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication fixed
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication compare
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication overload
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication virtual
```

Режимы:

| Аргумент | Что делает |
|---|---|
| `single` | 1000 заявок через `newSingleThreadExecutor` |
| `fixed` | 1000 заявок через `newFixedThreadPool(4)` |
| `cached` | 1000 заявок через `newCachedThreadPool` |
| `overload` | ограниченная очередь и политика `AbortPolicy` |
| `compare` | три прогона `single/fixed/cached` на одинаковой нагрузке |
| `virtual` | отдельный эксперимент fixed pool против virtual threads |
| `all` | сравнение, перегрузка и virtual-эксперимент подряд |

`System.exit()` не используется. После отчёта процесс завершается сам.

## Архитектура

```
ThreadPoolsApplication
        |
        v
ConcurrentBankSimulation ── создаёт и останавливает ──> ExecutorFactory
        |                                                |
        |                                                +─ single/fixed/cached/overload/virtual
        v
TransferDispatcher ── submit(Callable) ──> ExecutorService
        |                                      |
        |                                      v
        |                             ConcurrentBankTransferOperation
        |                                      |
        |                                      v
        |                             ConcurrentBank (синхронизация)
        v
Future<TransferResult> / results map / AtomicInteger-метрики
        ^
        |
DispatcherMonitor (ScheduledExecutorService)
```

Ключевые классы:

| Класс | Ответственность |
|---|---|
| `TransferOrder` | ID, счёт-источник, счёт-получатель, сумма, имитация задержки/ошибки |
| `TransferOperation` | интерфейс банковской операции |
| `ConcurrentBankTransferOperation` | вызывает `ConcurrentBank.transferDetailed` |
| `TransferDispatcher` | принимает заявки, отправляет в executor, хранит `Future`, собирает итоги |
| `ExecutorFactory` | создаёт пулы; владельцем жизненного цикла является симуляция |
| `DispatcherMonitor` | периодический снимок метрик и банковского инварианта |
| `AsyncReportService` | две независимые async-части и их объединение |
| `VirtualThreadsExperiment` | отдельный эксперимент с блокирующим ожиданием |
| `ConcurrentBankSimulation` | оркестрация, проверки и финальный отчёт |

### Кто владеет ExecutorService

`ExecutorFactory` только создаёт пул. Владеет им `ConcurrentBankSimulation`:
именно она вызывает `shutdown()`/`awaitTermination()` в `finally`. Диспетчер
получает готовый `ExecutorService` через конструктор и никогда не завершает
его сам. Это разделяет организацию исполнения и жизненный цикл ресурса.

## Этап 1. Диспетчер заявок

- Заявка: `TransferOrder(id, from, to, amount, simulatedDelayMillis, failWithException)`.
- `TransferDispatcher.submit` передаёт `Callable` в `ExecutorService`; отдельный
  `Thread` на каждую заявку не создаётся.
- Счётчики `received`, `submitted`, `completed`, `resolved` — `AtomicInteger`.
- Нагрузка по умолчанию: 6 счетов, 1000 заявок, среди них корректные,
  недостаток средств, неверная сумма, неизвестный счёт, перевод на тот же счёт
  и одна техническая ошибка.
- Для первых заявок выводятся имена worker threads. В прогоне `fixed` видно
  повторное использование четырёх потоков:

```
Unique worker threads: 4, sample: [fixed-worker-1, fixed-worker-2, fixed-worker-3, fixed-worker-4]
```

Инвариант проверяется после завершения клиентских изменений по согласованному
снимку `ConcurrentBank.consistentSnapshot()`. Сумма сравнивается с допуском
`AmountMath.approximatelyEqual`, потому что сумма дробных `double` может
отличаться на несколько ULP даже при корректных переводах.

## Этап 2. Сравнение Single / Fixed / Cached

Одинаковая нагрузка: 1000 заявок, 6 счетов, одинаковый seed, задержка 2 мс,
монитор отключён для чистоты замера. Реальный прогон:

| Режим | Время | Уникальных worker threads | Peak pending | SUCCESS | BUSINESS | ERROR | OVERLOAD | Инвариант |
|---|---:|---:|---:|---:|---:|---:|---:|---|
| SINGLE | 3068 ms | 1 | 1000 | 600 | 399 | 1 | 0 | OK |
| FIXED | 785 ms | 4 | 1000 | 600 | 399 | 1 | 0 | OK |
| CACHED | 26 ms | 273 | 1000 | 600 | 399 | 1 | 0 | OK |

Выводы:

- `single` обрабатывает всё одним потоком: очередь растёт до 1000, время
  максимальное.
- `fixed(4)` переиспользует четыре потока и даёт предсказуемую пропускную
  способность; очередь тоже может накапливаться.
- `cached` создаёт много потоков под блокирующие задачи и в этом эксперименте
  быстрее, но 273 потока — это цена в памяти и переключениях контекста.
  Наибольшее число потоков не гарантирует лучшую производительность всегда.
  На CPU-нагрузке или при ограниченном внешнем ресурсе cached может проиграть.

## Этап 3. Мониторинг по расписанию

`DispatcherMonitor` использует `ScheduledExecutorService`, а не собственный
цикл с `Thread.sleep`. Выбран `scheduleAtFixedRate`: проверка короткая, и
одинаковый интервал даёт равномерные снимки. Если проверка когда-нибудь
займёт больше периода, следующие запуски будут отложены; одна и та же задача
не выполняется параллельно сама с собой. `scheduleWithFixedDelay` отсчитывал
бы паузу после завершения проверки — это лучше для тяжёлых задач, но здесь
не требуется.

Пример последовательных сообщений:

```
[MONITOR] received=1 submitted=0 completed=0 pending=1 success=0 businessRejected=0 errors=0 overloadRejected=0
[MONITOR] bankTotal=600000 invariant=OK
[MONITOR] received=1000 submitted=1000 completed=644 pending=1000 success=0 businessRejected=0 errors=0 overloadRejected=0
[MONITOR] bankTotal=600000 invariant=OK
[MONITOR] stopped
```

Монитор не обходит счета по одному: `ConcurrentBank.totalBalance()` берёт
согласованный снимок с тем же глобальным порядком блокировок, что и перевод.
Иначе можно увидеть деньги «в пути» между списанием и зачислением и ошибочно
объявить потерю.

## Этап 4. Callable, Future и итоговый статус

`TransferDispatcher.submit` возвращает `Future<TransferResult>`. Сборщик
`collectResults(timeoutMillis)` обрабатывает:

- обычный результат `Callable`;
- бизнес-отказ (`REJECTED/BUSINESS`);
- `ExecutionException` — техническая ошибка (`ERROR`);
- `TimeoutException` — задача отменяется, заявка получает `ERROR` с причиной;
- `InterruptedException` — прерывание восстанавливается, оставшиеся заявки
  получают итоговый статус, а не теряются;
- `CancellationException`.

Для каждой принятой заявки в `ConcurrentHashMap` записывается ровно один
`TransferResult`; повторная запись игнорируется. В отчёте есть проверки:

```
All accepted requests resolved: true
Status counts consistent: true
Received = submitted + overload: true
```

## Этап 5. Перегрузка и ограниченная очередь

Для режима `overload` создаётся отдельный `ThreadPoolExecutor`:

- `corePoolSize = maximumPoolSize = 1`;
- `workQueue = new ArrayBlockingQueue<>(4)`;
- политика `AbortPolicy`.

При насыщении `submit` выбрасывает `RejectedExecutionException`, диспетчер ловит её
и сразу записывает `REJECTED/OVERLOAD`. Это не смешивается с бизнес-отказом
«недостаточно средств». Реальный прогон:

```
Received: 1000
Submitted to executor: 6
Completed tasks: 6
Resolved requests: 1000, pending: 0
SUCCESS: 2
REJECTED (business): 3
ERROR (technical): 1
REJECTED (overload): 994
Unique worker threads: 1, sample: [overload-worker-1]
Peak pending: 7
Bank total: initial=600000.0, final=600000.0, invariant=OK
All accepted requests resolved: true
Status counts consistent: true
Received = submitted + overload: true
```

Почему не `CallerRunsPolicy`: она не отбрасывает задачу, а выполняет её в
потоке-отправителе. Темп отправителя снижается, потому что он сам начинает
выполнять банковскую операцию и не может продолжать подачу с прежней
скоростью. Мы выбрали `AbortPolicy`, чтобы перегрузка была явной и измеримой
отдельным счётчиком. В README также зафиксировано, что фактически
неограниченная очередь (`LinkedBlockingQueue` без capacity) не доказывает
ограниченность ожидания.

## Этап 6. Асинхронный итоговый отчёт

`AsyncReportService` запускает две независимые операции через
`CompletableFuture.supplyAsync` на явно переданном executor:

1. статистика исполнения заявок;
2. согласованный снимок банка.

Объединение — `thenCombineAsync(..., executor)`. Внутри нет двух
последовательных блокирующих `get()`. Если один источник упал, его часть
остаётся `ReportPart.failure(...)`, отчёт помечается `REPORT IS INCOMPLETE`,
а недоступный баланс не подменяется нулём. Пример полного отчёта:

```
=== ASYNC COMBINED REPORT ===
Statistics:
  received=1000 submitted=1000 completed=1000 pending=0
  success=600 businessRejected=399 errors=1 overloadRejected=0
  uniqueWorkers=4 peakPending=1000 duration=772 ms
Bank snapshot:
  accounts=6 total=600000
  1000000000 Client 1: 105922.31
  ...
```

## Этап 7. Virtual Threads

Отдельный эксперимент: 1000 задач, каждая спит 20 мс (имитация блокирующего
I/O). Fixed pool — 8 потоков, второй запуск — virtual-thread-per-task.

| Режим | Задач | Sleep | Время | Уникальных потоков |
|---|---:|---:|---:|---:|
| FIXED | 1000 | 20 ms | 2600 ms | 8 |
| VIRTUAL | 1000 | 20 ms | 43 ms | 1000 |

Выигрыш связан с ожиданием: virtual threads дёшево паркуются на время
`Thread.sleep`, поэтому 1000 ожиданий перекрываются. Это не ускорение
CPU-вычислений. При реальной работе с БД или внешним API всё равно нужны
ограничение пула соединений, таймауты, backpressure и лимиты на стороне
сервиса: virtual threads не создают бесконечную пропускную способность БД.

## Этап 8. Корректное завершение

Последовательность в `ConcurrentBankSimulation.run`:

1. приём заявок;
2. `stopAccepting()` — новые заявки больше не принимаются;
3. `collectResults(timeout)` — все ранее принятые заявки получают итог;
4. `monitor.stop()` — периодическая задача отменяется, scheduler завершается;
5. `executor.shutdown()` + `awaitTermination`, при необходимости
   `shutdownNow()`;
6. печать финального отчёта.

Всё это обёрнуто в `try/finally`, поэтому выполняется и при ошибке отдельной
задачи, и при перегрузке. `System.exit()` не используется. В отчёте есть
флаги `Monitor stopped` и `Executor terminated`.

## Обязательные проверки и тесты

`src/test/java/bank/ThreadPoolPracticeTest.java` (11 тестов) проверяет:

- 1000 заявок, у каждой ровно один итоговый статус;
- сохранение банковского инварианта после внутренних переводов;
- отличие `OVERLOAD` от `BUSINESS`;
- корректность `AtomicInteger`-счётчиков под нагрузкой;
- `ExecutionException` не теряется и становится `ERROR`;
- `TimeoutException` становится `ERROR`, задача отменяется;
- периодический монитор отменяется, scheduler завершается;
- сравнение single/fixed/cached сохраняет инвариант;
- объединённый отчёт помечается неполным без подмены баланса нулём;
- `ConcurrentBank.transferDetailed` различает причины отказа;
- согласованный снимок содержит все счета.

Полный прогон: `296` тестов, `0` падений.

## Пример итогового консольного отчёта

```
=== THREAD POOL SIMULATION: FIXED ===
Orders: 1000 (assignment requires at least 1000)
Accounts: 6, initial balance: 100000.0
Received: 1000
Submitted to executor: 1000
Completed tasks: 1000
Resolved requests: 1000, pending: 0
SUCCESS: 600
REJECTED (business): 399
ERROR (technical): 1
REJECTED (overload): 0
Unique worker threads: 4, sample: [fixed-worker-1, fixed-worker-2, fixed-worker-3, fixed-worker-4]
Peak pending: 1000
Bank total: initial=600000.0, final=600000.0, invariant=OK
All accepted requests resolved: true
Status counts consistent: true
Received = submitted + overload: true
Monitor stopped: true
Executor terminated: true
Duration: 773 ms
```

## Ответы на вопросы защиты

1. **Почему задача и поток — не одно и то же?** Задача — это единица работы
   (`Callable`/`Runnable`), а поток — ресурс, который её выполняет. Один поток
   может выполнить много задач; одна задача может быть отклонена, отменена или
   выполнена в другом потоке.
2. **Что происходит с 1000 задачами при fixed pool из 4 потоков?** Четыре
   выполняются одновременно, остальные ждут в очереди. Время примерно
   `1000 / 4` порций; при блокирующих задачах пропускная способность
   ограничена четырьмя потоками.
3. **Чем опасен cached pool при тысячах блокирующих операций?** Он создаёт
   новый поток почти под каждую задачу, что даёт большое потребление памяти,
   переключения контекста и риск исчерпания ресурсов ОС.
4. **Разница `scheduleAtFixedRate` и `scheduleWithFixedDelay`?** Первый
   старается запускать задачу через фиксированный интервал от предыдущего
   запуска; второй отсчитывает интервал после завершения предыдущего запуска.
   При долгой задаче fixed rate может «догонять» и откладывать запуски, а
   fixed delay гарантирует паузу между завершением и следующим стартом.
5. **Когда `ThreadPoolExecutor` отвергает задачу и что делает
   `CallerRunsPolicy`?** Когда пул заполнен, очередь заполнена и нет
   возможности расширить пул. `CallerRunsPolicy` выполняет задачу в потоке,
   который вызвал `execute/submit`, тем самым замедляя отправителя и создавая
   backpressure.
6. **Почему `Future.get()` может заблокировать вызывающий поток?** Пока задача
   не завершена, `get()` ждёт; без таймаута ожидание может быть бесконечным,
   поэтому используется `get(timeout, unit)` и отмена.
7. **Почему `CompletableFuture` не делает `BankAccount` потокобезопасным?**
   Он организует асинхронные вычисления и их композицию, но не защищает
   изменяемое состояние. Синхронизация `deposit/withdraw/getBalance` и
   глобальный порядок блокировок остаются ответственностью банка.
8. **Почему монитор может показать неверную сумму даже при корректных
   переводах?** Если читать счета по одному в разное время, можно попасть в
   момент между списанием и зачислением. Нужен согласованный снимок с общим
   порядком блокировок или проверка инварианта после завершения изменений.
9. **Почему virtual threads не означают бесконечную пропускную способность
   БД?** Они снижают стоимость ожидания, но не увеличивают число соединений,
   пропускную способность диска/сети и лимиты внешнего сервиса. Нужны пулы
   соединений, таймауты и ограничение параллелизма.

## Уровни сложности

Реализованы все уровни: базовый (этапы 1, 3, 4, 8 и обязательные проверки),
повышенный (этапы 2, 5, 6) и дополнительный (этап 7; расширенный
согласованный снимок через `consistentSnapshot`).
