package bank.application;

import bank.TransferService;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.ports.AccountRepository;

/**
 * Этап 2 + 4: сценарий перевода по номерам счетов.
 * Зависит от абстракции AccountRepository (DIP), а не от HashMap.
 * Отчётами не занимается.
 */
public class TransferApplicationService {

    private final AccountRepository accounts;
    private final TransferService transferService;

    public TransferApplicationService(
            AccountRepository accounts,
            TransferService transferService) {
        if (accounts == null) {
            throw new IllegalArgumentException("Account repository must not be null");
        }
        if (transferService == null) {
            throw new IllegalArgumentException("Transfer service must not be null");
        }
        this.accounts = accounts;
        this.transferService = transferService;
    }

    public void transfer(AccountNumber fromNumber, AccountNumber toNumber, double amount) {
        BankAccount from = accounts.findById(fromNumber)
                .orElseThrow(() -> new IllegalArgumentException("Source account not found"));
        BankAccount to = accounts.findById(toNumber)
                .orElseThrow(() -> new IllegalArgumentException("Recipient account not found"));
        transferService.transfer(from, to, amount);
    }
}
