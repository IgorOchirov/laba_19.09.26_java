package bank.concurrent.pool;

import bank.domain.AccountNumber;

/**
 * Один счёт в согласованном снимке банка.
 */
public record AccountBalance(
        AccountNumber number,
        String owner,
        double balance) {
}
