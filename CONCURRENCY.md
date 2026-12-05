# Практика: многопоточность в mini-bank

## Как запустить

```bash
mvn -q test
mvn -q -DskipTests compile
java -cp target/classes bank.concurrent.MiniBankApplication
java -cp target/classes bank.concurrent.DeadlockDemo
```

## Структура

```
bank.concurrent
├── ConcurrentBank          # счета, атомарный перевод, счётчики, totalBalance
├── BankClient              # клиентский поток
├── BankMonitor             # фоновый контроль инварианта
├── StatisticsMonitor       # фоновый вывод статистики
├── MiniBankApplication     # сценарий запуска и финальный отчёт
├── SimulationConfig        # параметры симуляции
├── SimulationReport        # результат запуска
├── MoneyFormat             # формат сумм
└── DeadlockDemo            # эксперимент с circular wait
```

Дополнительно `bank.domain.BankAccount` сделан thread-safe: `deposit`,
`withdraw`, `getBalance` и изменение баланса синхронизированы.

## Этап 1. Клиенты работают одновременно

`BankClient` — `Runnable`, который многократно переводит деньги между двумя
счетами. Направление выбирается случайно, сумма — целое число от 100 до 5000.
Каждая сотая операция намеренно некорректна (`amount = 0`), чтобы проверить
счётчик неуспешных операций, не меняя балансы.

`MiniBankApplication` создаёт 5 счетов по 100 000 и 5 клиентских потоков:

* `client-1`: A ↔ B;
* `client-2`: B ↔ A;
* `client-3`: C ↔ D;
* `client-4`: D ↔ E;
* `client-5`: E ↔ C.

Одновременно работают 5 клиентов и 2 монитора — всего 7+ потоков.

## Этап 2. Банковский инвариант

До запуска вычисляется `INITIAL_TOTAL`, после завершения клиентов —
`FINAL_TOTAL`. Для целых сумм `double`-арифметика точна, поэтому инвариант
проверяется строго через `Double.compare`.

### Наблюдения без синхронизации

Если `deposit`/`withdraw` не синхронизированы, возможны:

* **потерянные обновления**: два потока читают старый `balance`, оба пишут
  новое значение, одно изменение теряется;
* **промежуточное состояние**: один поток уже списал деньги, но ещё не
  зачислил их на второй счёт;
* **несогласованное чтение**: `totalBalance()` видит часть счетов до перевода,
  часть после;
* **разные результаты при одном и том же коде** из-за планировщика ОС:
  порядок выполнения потоков недетерминирован.

### Shared mutable state

* `BankAccount.balance` — общий изменяемый баланс;
* `ConcurrentBank.accounts` — структура map (добавление/поиск);
* счётчики `successfulTransfers`, `failedTransfers`, `totalAttempts`;
* флаги `running` у мониторов;
* `Random` внутри `BankClient` не общий: у каждого клиента свой экземпляр.

### Составные операции

* `withdraw`: проверка достаточности средств + уменьшение баланса;
* `deposit`: увеличение баланса;
* `transfer`: списание с одного счёта + зачисление на другой;
* `totalBalance`: суммирование нескольких счетов;
* `successful + failed == attempts`: согласованное обновление нескольких
  счётчиков.

## Этап 3. Thread-safe состояние счёта

В `BankAccount` синхронизированы минимальные критические секции:

```java
public synchronized void deposit(double amount) { ... }
public synchronized void withdraw(double amount) { ... }
public synchronized double getBalance() { return balance; }
```

Монитор — сам объект счёта (`this`). Синхронизированы также
`increaseBalance`, `decreaseBalance` и `toString`. Благодаря этому
`withdraw` не может проверить баланс, а затем изменить его, пока другой поток
меняет тот же счёт.

Map счетов в `ConcurrentBank` защищён отдельным `accountsLock`: это отделяет
структурные операции map от балансов счетов.

## Этап 4. Атомарный перевод

`ConcurrentBank.transfer`:

1. увеличивает `totalAttempts`;
2. проверяет входные данные;
3. находит оба счёта;
4. захватывает оба монитора **в едином порядке**;
5. выполняет `withdraw` и `deposit`;
6. при ошибке зачисления делает откат `from.deposit(amount)`;
7. увеличивает ровно один счётчик — `successful` или `failed`.

Другой поток не может увидеть состояние «с одного счёта списали, на другой
ещё не зачислили»: оба счёта удерживаются мониторами на всё время перевода.
`totalBalance()` дополнительно захватывает все счета в том же порядке, поэтому
монитор видит только согласованный итог.

## Этап 5. Deadlock: точная последовательность

Наивный алгоритм:

```java
synchronized (from) {
    synchronized (to) {
        // withdraw + deposit
    }
}
```

При одновременных `A -> B` и `B -> A` возможен сценарий:

```
Thread 1 locked A
Thread 2 locked B
Thread 1 waits for B
Thread 2 waits for A
```

Это **circular wait**: поток 1 удерживает A и ждёт B, поток 2 удерживает B и
ждёт A. Ни один не может освободить свой первый монитор, поэтому оба остаются
в состоянии `BLOCKED` навсегда. Выполняются все четыре условия deadlock:
mutual exclusion, hold-and-wait, no preemption, circular wait.

`DeadlockDemo` детерминированно воспроизводит сценарий: оба потока захватывают
свой первый счёт, затем синхронизируются через `AtomicInteger` + `Thread.yield()`
и пытаются захватить второй. Потоки — daemon, поэтому JVM завершается после
возврата из `main`, даже если они остались заблокированы.

Фактический вывод:

```
thread-1 locked 1000000001
thread-2 locked 1000000002
thread-1 waits for 1000000002
thread-2 waits for 1000000001
thread-1 state: BLOCKED
thread-2 state: BLOCKED
circular wait: thread-1 holds A and waits for B; thread-2 holds B and waits for A
JVM deadlock detector: 2 threads
```

## Этап 6. Устранение deadlock

Все переводы используют единый глобальный порядок блокировок — по строковому
значению `AccountNumber`:

```java
BankAccount first  = ACCOUNT_ORDER.compare(from, to) <= 0 ? from : to;
BankAccount second = first == from ? to : from;

synchronized (first) {
    synchronized (second) {
        // перевод
    }
}
```

`totalBalance()` сортирует счета тем же компаратором и захватывает их в том же
порядке. Поскольку все потоки запрашивают ресурсы в одном и том же порядке,
цикл в графе ожиданий невозможен. Одновременные `A -> B` и `B -> A`
завершаются без взаимной блокировки (проверяется тестом
`oppositeTransfersCompleteWithoutDeadlock`).

## Этап 7. Bank Monitor

`BankMonitor` периодически:

* вычисляет `bank.totalBalance()`;
* сравнивает с ожидаемым значением;
* печатает `[MONITOR] total=... OK` или `ERROR`.

Пример:

```
[MONITOR] total=500000 OK
[MONITOR] total=500000 OK
```

`totalBalance()` блокирует все счета в глобальном порядке, поэтому монитор не
видит промежуточное состояние перевода.

## Этап 8. Graceful shutdown

В мониторах есть:

```java
private volatile boolean running = true;

public void stop() {
    running = false;
}
```

`main` после завершения клиентов вызывает:

```java
bankMonitor.stop();
statisticsMonitor.stop();
bankMonitorThread.interrupt();
statisticsThread.interrupt();
bankMonitorThread.join();
statisticsThread.join();
```

Почему так:

* обычный `boolean` может быть не виден другому потоку из-за кэширования и
  JIT-оптимизаций; `volatile` гарантирует видимость записи;
* `interrupt()` прерывает `Thread.sleep(...)`, чтобы монитор не ждал окончания
  интервала;
* `join()` гарантирует, что служебные потоки действительно завершились до
  финального отчёта;
* `System.exit()` не используется, потоки не остаются работать бесконечно.

## Этап 9. Потокобезопасная статистика

`ConcurrentBank` использует `AtomicInteger`:

```java
private final AtomicInteger successfulTransfers = new AtomicInteger();
private final AtomicInteger failedTransfers = new AtomicInteger();
private final AtomicInteger totalAttempts = new AtomicInteger();
```

`incrementAndGet()` — атомарная операция read-modify-write, поэтому обновления
из клиентских потоков не теряются. После остановки всех клиентов выполняется:

```
successfulTransfers + failedTransfers == totalAttempts
```

Обычный `int count++` не подходит: это три операции (чтение, сложение, запись),
которые могут чередоваться у разных потоков.

## Этап 10. Statistics Monitor

`StatisticsMonitor` работает одновременно с клиентами и `BankMonitor` и
периодически печатает:

```
[STATISTICS]
success = 34010
failed = 843
operations/sec ~= 684537.7
```

Скорость считается по приросту `totalAttempts` за интервал времени.

## Этап 11. Финальный отчёт

После остановки всех потоков `main` печатает:

```
=== FINAL REPORT ===
Initial total: 500000
Final total: 500000
Successful transfers: 488647
Failed transfers: 11353
Total attempts: 500000
Bank invariant: OK
All workers stopped.
Duration: 157 ms
```

## Замечание о деньгах и `double`

Симуляция использует целые суммы (100, 1000, 5000 и т.п.). Для целых чисел в
пределах `2^53` сложение и вычитание `double` точны, поэтому инвариант
сравнивается строго. Если понадобятся дробные суммы (копейки), для точного
инварианта лучше хранить деньги в `long` (копейки) или использовать
`BigDecimal`, а не `double`.

## Соблюдение ограничений

Использовано: `Thread`, `Runnable`, `synchronized`, `volatile`,
`AtomicInteger`, `Thread.interrupt()`, `Thread.join()`.

Не использовано: `ExecutorService`, `Future`/`CompletableFuture`, virtual
threads, `ReentrantLock`/`Condition`, concurrent collections.
