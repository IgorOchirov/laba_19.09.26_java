package bank.application;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.ports.AccountRepository;

import java.util.List;
import java.util.Optional;

/**
 * Этап 2: управление счетами. Не зависит от TransferService.
 */
public class AccountService {

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        if (accounts == null) {
            throw new IllegalArgumentException("Account repository must not be null");
        }
        this.accounts = accounts;
    }

    public void open(BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account must not be null");
        }
        accounts.save(account);
    }

    public Optional<BankAccount> find(AccountNumber number) {
        return accounts.findById(number);
    }

    public boolean close(AccountNumber number) {
        return accounts.deleteById(number);
    }

    public List<BankAccount> findAll() {
        return accounts.findAll();
    }
}
