package bank.ports;

import bank.domain.BankAccount;

/**
 * Узкий порт сохранения счёта (ISP).
 */
public interface AccountWriter {

    void save(BankAccount account);
}
