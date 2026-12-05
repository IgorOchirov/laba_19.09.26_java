package bank.ports;

import bank.domain.AccountNumber;

/**
 * Узкий порт удаления счёта (ISP).
 */
public interface AccountDeleter {

    boolean deleteById(AccountNumber number);
}
