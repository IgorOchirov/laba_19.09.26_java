package bank.ports;

import bank.domain.BankAccount;

import java.util.List;

/**
 * Узкий порт чтения всех счетов (ISP).
 */
public interface AccountQuery {

    List<BankAccount> findAll();
}
