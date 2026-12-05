package bank.dto;

import bank.domain.BankAccount;

/**
 * Этап 1: DTO счёта для внешнего представления (файл/API).
 * Не содержит поведения домена и не зависит от внутренних правил BankAccount.
 */
public record AccountDto(
        String number,
        String owner,
        double balance,
        String type) {

    public static AccountDto fromDomain(BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account must not be null");
        }
        return new AccountDto(
                account.getId().value(),
                account.getOwner(),
                account.getBalance(),
                account.getClass().getSimpleName()
        );
    }
}
