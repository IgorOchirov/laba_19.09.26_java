# Практика: Files, JSON, HTTP, Annotations и Reflection

## Этап 1. DTO для внешнего представления

Добавлены `bank.dto.AccountDto`, `bank.dto.TransactionDto`, `bank.dto.RateDto` и
mapper-методы `fromDomain(...)`.

### Почему DTO может отличаться от BankAccount

* **Разные причины изменения.** `BankAccount` меняется из-за бизнес-правил
  (лимиты, комиссии, овердрафт), а DTO — из-за требований внешнего формата
  (имя поля, тип, версия API/файла).
* **Разный набор данных.** В DTO может быть плоское поле `type` вместо
  иерархии классов, строковый номер вместо `AccountNumber`, `from/to` вместо
  одного `account`.
* **Безопасность и инкапсуляция.** DTO не отдаёт наружу внутренние поля,
  поведение и инварианты домена.
* **Стабильность контракта.** Внешний формат должен быть стабильным, даже если
  доменная модель рефакторится.

### Почему domain-object и API/file-format — не одно и то же

Сериализация домена напрямую жёстко связывает бизнес-модель с внешним
контрактом: любое изменение домена ломает файлы/API клиентов, а требования
формата начинают диктовать устройство домена. DTO — это явная граница
перевода: домен → DTO → JSON/CSV/HTTP и обратно. Поэтому `toString()` не
используется как контракт хранения, а маппинг выполняется отдельными методами.

## Этапы 2–4. Текстовые файлы

* `bank.files.TransactionFileExporter` — пишет `id;from;to;amount;status`,
  создаёт родительские каталоги, использует `Path`/`Files`, не полагается на
  `toString()`.
* `bank.files.TransactionFileImporter` — читает файл, пропускает заголовок и
  пустые строки, разбирает `amount` в `double`, `status` через
  `TransactionStatus.valueOf()`. Политика ошибок — понятное
  `IllegalArgumentException` с номером строки.
* `countSuccessful(Path)` — потоковая статистика через `Files.lines(...)` без
  `readAllLines()`, поэтому подходит для больших файлов.

## Этапы 5–7. JSON и Jackson

* В `pom.xml` добавлен `jackson-databind` 2.18.2.
* `bank.json.JsonStorage` сохраняет `List<AccountDto>` через
  `writerWithDefaultPrettyPrinter()` и читает через
  `TypeReference<List<AccountDto>>`.
* `JsonStorageTest` проверяет round-trip, пустой список, счета разных типов,
  невалидный JSON и отсутствующий файл.

## Этапы 8–9. HTTP и JSON-ответ

* `bank.http.ExternalRatesClient` выполняет GET через `HttpClient`, проверяет
  `statusCode() / 100 != 2` и бросает `IllegalStateException`.
* `getRate(...)` разбирает тело ответа в `bank.dto.RateDto` через Jackson.
* Тесты поднимают локальный `com.sun.net.httpserver.HttpServer`, поэтому не
  зависят от интернета.

## Этапы 10–11. Аннотации и reflection

* `bank.annotations.Audited` — `@Retention(RUNTIME)`, `@Target(TYPE)`;
  `TransferService` помечен `@Audited`.
* `bank.annotations.RequiresRole` — `@Retention(RUNTIME)`,
  `@Target(METHOD)`, параметр `value()`;
  `BankService.closeAccount` помечен `@RequiresRole("ADMIN")`.
* `bank.reflection.AnnotationInspector` выводит полное имя класса, наличие
  `@Audited`, declared methods и роли методов через `getAnnotation(...)`.

## Структура новых пакетов

```
bank.dto          AccountDto, TransactionDto, RateDto
bank.files        TransactionFileExporter, TransactionFileImporter
bank.json         JsonStorage
bank.http         ExternalRatesClient
bank.annotations  Audited, RequiresRole
bank.reflection   AnnotationInspector
```
