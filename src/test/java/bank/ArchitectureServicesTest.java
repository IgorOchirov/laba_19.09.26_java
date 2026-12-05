package bank;

import bank.adapters.InMemoryAccountRepository;
import bank.application.AccountService;
import bank.application.TransferApplicationService;
import bank.domain.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 2: BankService разделён на AccountService и TransferApplicationService,
 * отчёты вынесены в отдельный BankReportService.
 */
class ArchitectureServicesTest {

    @Test
    void accountServiceWorksWithoutTransferService() {
        InMemoryAccountRepository accounts = new InMemoryAccountRepository();
        AccountService service = new AccountService(accounts);
        BankAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 1_000);

        service.open(account);

        assertAll(
                () -> assertSame(account, service.find(account.getId()).orElseThrow()),
                () -> assertTrue(service.close(account.getId())),
                () -> assertTrue(service.find(account.getId()).isEmpty())
        );
    }

    @Test
    void accountServiceRejectsNullAccount() {
        AccountService service = new AccountService(new InMemoryAccountRepository());

        assertThrows(IllegalArgumentException.class, () -> service.open(null));
    }

    @Test
    void transferApplicationServiceDoesNotOwnReports() {
        assertAll(
                () -> assertThrows(NoSuchMethodException.class, () ->
                        TransferApplicationService.class.getMethod("countByAccount", List.class)),
                () -> assertThrows(NoSuchMethodException.class, () ->
                        TransferApplicationService.class.getMethod("totalAmountByAccount", List.class)),
                () -> assertThrows(NoSuchMethodException.class, () ->
                        TransferApplicationService.class.getMethod("totalBalance", List.class))
        );
    }

    @Test
    void transferByNumbersThroughApplicationService() {
        InMemoryAccountRepository accounts = new InMemoryAccountRepository();
        AccountNumber fromNumber = new AccountNumber("1111111111");
        AccountNumber toNumber = new AccountNumber("2222222222");
        accounts.save(new DebitAccount(fromNumber, "Иванов", 10_000));
        accounts.save(new DebitAccount(toNumber, "Петров", 2_000));
        TransferApplicationService service = new TransferApplicationService(
                accounts, transferService());

        service.transfer(fromNumber, toNumber, 5_000);

        assertAll(
                () -> assertEquals(5_000, accounts.findById(fromNumber).orElseThrow().getBalance(), 0.0001),
                () -> assertEquals(7_000, accounts.findById(toNumber).orElseThrow().getBalance(), 0.0001)
        );
    }

    @Test
    void transferApplicationServiceChecksMissingAccounts() {
        InMemoryAccountRepository accounts = new InMemoryAccountRepository();
        AccountNumber fromNumber = new AccountNumber("1111111111");
        accounts.save(new DebitAccount(fromNumber, "Иванов", 10_000));
        TransferApplicationService service = new TransferApplicationService(
                accounts, transferService());

        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () ->
                        service.transfer(new AccountNumber("9999999999"), fromNumber, 1_000)),
                () -> assertThrows(IllegalArgumentException.class, () ->
                        service.transfer(fromNumber, new AccountNumber("9999999999"), 1_000)),
                () -> assertEquals(10_000, accounts.findById(fromNumber).orElseThrow().getBalance(), 0.0001)
        );
    }

    @Test
    void transferRulesRemainTheSame() {
        InMemoryAccountRepository accounts = new InMemoryAccountRepository();
        AccountNumber fromNumber = new AccountNumber("1111111111");
        AccountNumber toNumber = new AccountNumber("2222222222");
        accounts.save(new DebitAccount(fromNumber, "Иванов", 1_000));
        accounts.save(new DebitAccount(toNumber, "Петров", 2_000));
        TransferApplicationService service = new TransferApplicationService(
                accounts, transferService());

        assertAll(
                () -> assertThrows(InsufficientFundsException.class, () ->
                        service.transfer(fromNumber, toNumber, 5_000)),
                () -> assertEquals(1_000, accounts.findById(fromNumber).orElseThrow().getBalance(), 0.0001),
                () -> assertEquals(2_000, accounts.findById(toNumber).orElseThrow().getBalance(), 0.0001)
        );
    }

    private TransferService transferService() {
        return new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
    }
}
