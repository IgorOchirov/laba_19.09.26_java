package bank.ports;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;

import java.util.Optional;

/**
 * Узкий порт чтения счёта (ISP: клиенту не навязываются методы записи/удаления).
 */
public interface AccountReader {

    Optional<BankAccount> findById(AccountNumber number);
}
