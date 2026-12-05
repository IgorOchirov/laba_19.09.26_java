package bank;

import bank.adapters.ConsoleNotificationAdapter;
import bank.adapters.InMemoryAccountRepository;
import bank.adapters.RepositoryAccountAdapter;
import bank.application.TransferApplicationService;
import bank.domain.*;
import bank.ports.AccountRepository;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 4-5 (DIP + Adapter): прикладной слой зависит от порта,
 * а HashMap/консоль спрятаны в адаптерах.
 */
class DipAdapterTest {

    @Test
    void inMemoryRepositoryImplementsAccountPort() {
        AccountRepository repository = new InMemoryAccountRepository();
        BankAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 1_000);

        repository.save(account);

        assertAll(
                () -> assertTrue(AccountRepository.class.isInterface()),
                () -> assertSame(account, repository.findById(account.getId()).orElseThrow()),
                () -> assertEquals(1, repository.findAll().size()),
                () -> assertTrue(repository.deleteById(account.getId())),
                () -> assertTrue(repository.findById(account.getId()).isEmpty())
        );
    }

    @Test
    void applicationServiceWorksWithAnyAccountRepositoryImplementation() {
        AccountRepository custom = new MapAccountRepository();
        AccountNumber fromNumber = new AccountNumber("1111111111");
        AccountNumber toNumber = new AccountNumber("2222222222");
        custom.save(new DebitAccount(fromNumber, "Иванов", 10_000));
        custom.save(new DebitAccount(toNumber, "Петров", 0));
        TransferApplicationService service = new TransferApplicationService(
                custom, transferService());

        service.transfer(fromNumber, toNumber, 4_000);

        assertAll(
                () -> assertEquals(6_000, custom.findById(fromNumber).orElseThrow().getBalance(), 0.0001),
                () -> assertEquals(4_000, custom.findById(toNumber).orElseThrow().getBalance(), 0.0001)
        );
    }

    @Test
    void repositoryAccountAdapterAdaptsLegacyRepository() {
        Repository<AccountNumber, BankAccount> legacy = new InMemoryRepository<>();
        AccountRepository adapter = new RepositoryAccountAdapter(legacy);
        BankAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 1_000);

        adapter.save(account);

        assertSame(account, adapter.findById(account.getId()).orElseThrow());
    }

    @Test
    void consoleNotificationAdapterPrintsMessage() {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            new ConsoleNotificationAdapter().notify("Transfer completed");
        } finally {
            System.setOut(originalOut);
        }

        assertEquals("Transfer completed",
                output.toString(StandardCharsets.UTF_8).trim());
    }

    private TransferService transferService() {
        return new TransferService(
                new NoCommission(),
                new FakeNotificationService(),
                new BlockedAccountRegistry(),
                new TransactionJournal()
        );
    }

    private static final class MapAccountRepository implements AccountRepository {

        private final Map<AccountNumber, BankAccount> data = new HashMap<>();

        @Override
        public Optional<BankAccount> findById(AccountNumber number) {
            return Optional.ofNullable(data.get(number));
        }

        @Override
        public void save(BankAccount account) {
            data.put(account.getId(), account);
        }

        @Override
        public boolean deleteById(AccountNumber number) {
            return data.remove(number) != null;
        }

        @Override
        public List<BankAccount> findAll() {
            return new ArrayList<>(data.values());
        }
    }
}
