package bank;

import bank.domain.*;
import bank.ports.*;

public record TransferRequest(
        AccountNumber from,
        AccountNumber to,
        double amount) {
}
