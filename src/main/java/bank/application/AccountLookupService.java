package bank.application;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.ports.AccountReader;

import java.util.Optional;

/**
 * Этап 10 (ISP): сервис, которому нужна только операция чтения.
 * Ему можно передать реализацию AccountReader без методов записи и удаления.
 */
public class AccountLookupService {

    private final AccountReader reader;

    public AccountLookupService(AccountReader reader) {
        if (reader == null) {
            throw new IllegalArgumentException("Account reader must not be null");
        }
        this.reader = reader;
    }

    public Optional<BankAccount> byNumber(AccountNumber number) {
        return reader.findById(number);
    }
}
