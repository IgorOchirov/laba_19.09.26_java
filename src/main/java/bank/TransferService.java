package bank;

import bank.annotations.Audited;
import bank.domain.*;
import bank.ports.*;

@Audited
public class TransferService {

    private static final double TRANSFER_LIMIT = 50_000;

    private final CommissionPolicy commissionPolicy;
    private final NotificationService notificationService;
    private final BlockedAccountRegistry blockedAccounts;
    private final TransactionJournal transactionJournal;
    private long nextTransactionId = 1L;

    public TransferService(
            CommissionPolicy commissionPolicy,
            NotificationService notificationService,
            BlockedAccountRegistry blockedAccounts,
            TransactionJournal transactionJournal) {
        if (commissionPolicy == null) {
            throw new IllegalArgumentException("Политика комиссии не может быть null");
        }
        if (notificationService == null) {
            throw new IllegalArgumentException("Сервис уведомлений не может быть null");
        }
        if (blockedAccounts == null) {
            throw new IllegalArgumentException("Реестр заблокированных счетов не может быть null");
        }
        if (transactionJournal == null) {
            throw new IllegalArgumentException("Журнал транзакций не может быть null");
        }
        this.commissionPolicy = commissionPolicy;
        this.notificationService = notificationService;
        this.blockedAccounts = blockedAccounts;
        this.transactionJournal = transactionJournal;
    }

    public boolean isBlocked(BankAccount account) {
        return blockedAccounts.isBlocked(account.getId());
    }

    public void transfer(BankAccount from, BankAccount to, double amount) {
        // всё проверяем до любых изменений балансов
        if (from == null || to == null) {
            throw new IllegalArgumentException("Accounts must not be null");
        }
        if (blockedAccounts.isBlocked(from.getNumber())) {
            throw new IllegalStateException("Source account is blocked");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (from == to) {
            throw new IllegalArgumentException("Cannot transfer to the same account");
        }
        if (amount > TRANSFER_LIMIT) {
            throw new TransferLimitExceededException("Transfer limit exceeded");
        }

        double commission = commissionPolicy.calculate(amount);
        from.withdraw(amount + commission);

        to.deposit(amount);
        transactionJournal.add(new Transaction(
                nextTransactionId++,
                TransactionType.TRANSFER,
                from.getNumber(),
                amount,
                TransactionStatus.SUCCESS
        ));
        notificationService.notify("Transfer " + amount + " completed");
    }
}
