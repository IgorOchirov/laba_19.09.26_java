package bank;

import bank.domain.*;
import bank.ports.*;

/**
 * Этап 6: проекция счёта для отображения клиенту.
 */
public record AccountSummary(
        AccountNumber number,
        String type,
        double balance) {
}
