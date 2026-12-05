# Архитектура mini-bank (SOLID, паттерны, Clean Architecture)

## Этап 1. Архитектурная диагностика BankService

Исходный `BankService` смешивал несколько причин для изменения:

| Ответственность | Почему класс меняется |
|---|---|
| Управление счетами (`openAccount`, `findAccount`, `closeAccount`) | меняются правила открытия/закрытия счетов |
| Переводы (`transfer`) | меняются лимиты, комиссии, проверки |
| Отчёты (`report`) | меняются метрики и формат аналитики |
| Экспорт (`exportCsv`) | меняется формат файла/библиотека экспорта |
| Вывод пользователю (`print`) | меняется консоль/UI/логирование |

Это нарушение **SRP**: у класса пять независимых причин для изменения. Следствия —
разрастание `if/else`, сложность тестирования и высокая связанность.

Решение: разделить на `AccountService`, `TransferApplicationService` и
`BankReportService`; `BankService` оставлен как тонкий фасад для обратной
совместимости существующего кода и тестов.

## Этап 2. Разделение BankService

* `bank.application.AccountService` — открытие, поиск (`Optional`), закрытие счёта.
  Не зависит от `TransferService`.
* `bank.application.TransferApplicationService` — перевод по номерам счетов,
  зависит от `AccountRepository` и `TransferService`, отчётами не занимается.
* `bank.application.BankReportService` — отдельная аналитика: количество и сумма
  операций, общий баланс.

Тесты: `ArchitectureServicesTest` (AccountService без TransferService,
отсутствие отчётных методов у TransferApplicationService, неизменность правил
перевода).

## Этап 3. OCP: Strategy вместо if-else

`CommissionPolicy` — функциональный интерфейс-стратегия. Добавлены реализации
без изменения `TransferService`:

* `VipCommissionPolicy` — 0.2%;
* `FixedCommissionPolicy` — фиксированная сумма;
* `ProgressiveCommissionPolicy` — 0.5% до 100 000, затем 1%;
* `WeekendCommissionPolicy` — разные ставки в будни/выходные, `Clock`
  передаётся снаружи для тестируемости.

Тесты: `CommissionStrategyTest`.

## Этап 4. DIP: зависимость от абстракций

`TransferApplicationService` и `AccountService` зависят от порта
`bank.ports.AccountRepository`, а не от `HashMap`/`InMemoryRepository`.
`RepositoryAccountAdapter` позволяет использовать существующий generic
`Repository` там, где ожидается порт.

## Этап 5. Port и Adapter

* **Port** — интерфейс, принадлежащий внутреннему слою:
  `bank.ports.NotificationService`, `bank.ports.AccountRepository`.
* **Adapter** — реализация порта во внешнем слое:
  `bank.adapters.ConsoleNotificationAdapter`,
  `bank.adapters.InMemoryAccountRepository`.

То есть `NotificationService` — порт, `ConsoleNotificationAdapter` — адаптер.
Аналогично `AccountRepository` — порт, `InMemoryAccountRepository` — адаптер.

## Этап 6. Factory

`bank.domain.AccountType`, `AccountFactory`, `DefaultAccountFactory` создают
`DebitAccount` / `CreditAccount` / `SavingsAccount` через `switch`, убирая
разрастающийся `if-else` из клиентского кода.

## Этап 7. Decorator

`LoggingNotificationDecorator`, `CountingNotificationDecorator`,
`PrefixNotificationDecorator`, `RetryNotificationDecorator` реализуют
`NotificationService` и оборачивают другой `NotificationService`. Поведение
добавляется без изменения сервиса переводов.

## Этап 8. Observer

`bank.ports.TransferListener` + `bank.application.TransferEventPublisher`
позволяют нескольким подписчикам получать событие о завершённом переводе.

**Strategy vs Observer:** Strategy выбирает один алгоритм поведения
(например, одну политику комиссии). Observer уведомляет несколько подписчиков
о произошедшем событии.

## Этап 9. Clean Architecture: пакеты

```
bank
├── domain
│   ├── BankAccount, DebitAccount, CreditAccount, SavingsAccount
│   ├── AccountNumber, Transaction, TransactionType, TransactionStatus
│   ├── CommissionPolicy + стратегии
│   ├── AccountType, AccountFactory, DefaultAccountFactory
│   └── исключения домена
├── application
│   ├── AccountService
│   ├── TransferApplicationService
│   ├── BankReportService
│   ├── AccountLookupService
│   └── TransferEventPublisher
├── ports
│   ├── AccountRepository (AccountReader/Writer/Deleter/Query)
│   ├── NotificationService
│   └── TransferListener
└── adapters
    ├── InMemoryAccountRepository
    ├── RepositoryAccountAdapter
    ├── ConsoleNotificationAdapter
    └── декораторы уведомлений
```

Правило зависимостей:

```
adapters ───────► ports
application ─────► ports + domain
domain ──────────► ни от чего внешнего
```

`domain` не импортирует Spring, JDBC, JSON или Console API. Внешние детали
(хранение, вывод) находятся в `adapters`. Старые утилиты и демонстрационные
классы остались в корне `bank` для обратной совместимости; новый код следует
слоистой схеме.

## Этап 10. ISP и LSP

**ISP.** Вместо «MegaRepository» порт разбит на `AccountReader`,
`AccountWriter`, `AccountDeleter`, `AccountQuery`; `AccountRepository`
собирает их. `AccountLookupService` зависит только от `AccountReader` и не
требует от реализации методов записи/удаления.

**LSP.** Иерархия `BankAccount` подставляема: `DebitAccount`,
`SavingsAccount`, `CreditAccount` используются через базовый тип, `withdraw`
не бросает `UnsupportedOperationException`, а соблюдает контракт через
`getAvailableAmount()`. Отрицательный баланс `CreditAccount` — документированная
часть его поведения, а не нарушение контракта. Тесты: `IspLspTest`.
