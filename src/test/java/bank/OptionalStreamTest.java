package bank;

import bank.domain.*;
import bank.ports.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 6: findFirst + Optional.
 */
class OptionalStreamTest {

    private Repository<AccountNumber, BankAccount> accounts;
    private BankService bank;

    @BeforeEach
    void setUp() {
        accounts = new InMemoryRepository<>();
        bank = new BankService(accounts, transferService());
        bank.openAccount(new DebitAccount(new AccountNumber("1111111111"), "Иванов", 50_000));
        bank.openAccount(new DebitAccount(new AccountNumber("2222222222"), "Петров", 150_000));
        bank.openAccount(new CreditAccount(new AccountNumber("3333333333"), "Сидоров", 200_000, 10_000));
    }

    @Test
    void returnsFirstRichAccount() {
        BankAccount account = bank.findFirstRichAccount(100_000)
                .orElseThrow(() -> new IllegalStateException("No rich account"));

        assertTrue(account.getBalance() >= 100_000);
    }

    @Test
    void returnsEmptyOptionalWhenNoRichAccount() {
        assertTrue(bank.findFirstRichAccount(1_000_000).isEmpty());
    }

    @Test
    void orElseThrowIsTriggeredWhenNothingFound() {
        assertThrows(IllegalStateException.class, () -> bank.findFirstRichAccount(1_000_000)
                .orElseThrow(() -> new IllegalStateException("No rich account")));
    }

    @Test
    void mapsOptionalToLabelOrFallback() {
        String label = bank.findFirstRichAccount(180_000)
                .map(account -> account.getId().value())
                .orElse("not found");
        String missing = bank.findFirstRichAccount(1_000_000)
                .map(account -> account.getId().value())
                .orElse("not found");

        assertAll(
                () -> assertEquals("3333333333", label),
                () -> assertEquals("not found", missing)
        );
    }

    @Test
    void findFirstRespectsSourceOrder() {
        List<String> matching = new ArrayList<>();
        for (BankAccount account : accounts.findAll()) {
            if (account.getBalance() >= 100_000) {
                matching.add(account.getNumber().value());
            }
        }

        Optional<BankAccount> first = bank.findFirstRichAccount(100_000);

        assertAll(
                () -> assertTrue(first.isPresent()),
                () -> assertEquals(matching.get(0), first.orElseThrow().getNumber().value())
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
