# laba_19.09.26_java_stage1-9

laba_26.09.26_java_stage 1-14

laba_03.10.26_java_stage 1-8

laba_10.10.26_java_stage 1-5

лаба 17.10.26 1-5

лаба 24.10.26 1-7

лаба 31.10.26 1-9

лаба 07.11.26 1-10

лаба 14.11.26 1-11

лаба 21.11.26 1-9

лаба 28.11.26 1-8

лаба 27–28 — диспетчер заявок и пулы потоков

## Документация

- [ARCHITECTURE.md](ARCHITECTURE.md) — SOLID, паттерны, Clean Architecture
- [FILES_JSON_HTTP.md](FILES_JSON_HTTP.md) — файлы, JSON, HTTP, аннотации, рефлексия
- [CONCURRENCY.md](CONCURRENCY.md) — потоки, синхронизация, мониторы, deadlock
- [THREAD_POOLS.md](THREAD_POOLS.md) — практика 27–28: пулы потоков, Future,
  перегрузка, CompletableFuture, virtual threads

## Сборка и тесты

```bash
mvn -q test
mvn -q -DskipTests compile
```

## Запуск симуляций

Старая симуляция на ручных потоках:

```bash
java -cp target/classes bank.concurrent.MiniBankApplication
```

Практика 27–28:

```bash
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication fixed
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication compare
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication overload
java -cp target/classes bank.concurrent.pool.ThreadPoolsApplication virtual
```

Подробности, таблицы экспериментов и примеры отчётов — в
[THREAD_POOLS.md](THREAD_POOLS.md).
