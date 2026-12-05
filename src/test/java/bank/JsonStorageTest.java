package bank;

import bank.dto.AccountDto;
import bank.json.JsonStorage;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 5-7: Jackson, JSON-хранилище и round-trip.
 */
class JsonStorageTest {

    @TempDir
    Path tempDir;

    private final JsonStorage storage = new JsonStorage();

    @Test
    void roundTripPreservesMeaning() throws IOException {
        List<AccountDto> source = List.of(
                new AccountDto("1111111111", "Иванов", 1_000, "DebitAccount"),
                new AccountDto("2222222222", "Петров", 3_000, "SavingsAccount"),
                new AccountDto("3333333333", "Сидоров", 2_000, "CreditAccount")
        );
        Path path = tempDir.resolve("accounts.json");

        storage.saveAccounts(path, source);
        List<AccountDto> restored = storage.loadAccounts(path);

        assertEquals(source, restored);
    }

    @Test
    void emptyListRoundTrip() throws IOException {
        Path path = tempDir.resolve("empty.json");

        storage.saveAccounts(path, List.of());

        assertAll(
                () -> assertTrue(Files.exists(path)),
                () -> assertEquals(List.of(), storage.loadAccounts(path))
        );
    }

    @Test
    void createsParentDirectories() throws IOException {
        Path path = tempDir.resolve("nested").resolve("dir").resolve("accounts.json");

        storage.saveAccounts(path, List.of(
                new AccountDto("1111111111", "Иванов", 1_000, "DebitAccount")));

        assertTrue(Files.exists(path));
    }

    @Test
    void invalidJsonFails() throws IOException {
        Path path = tempDir.resolve("broken.json");
        Files.writeString(path, "{not valid json", StandardCharsets.UTF_8);

        assertThrows(JsonProcessingException.class, () -> storage.loadAccounts(path));
    }

    @Test
    void missingFileFails() {
        Path path = tempDir.resolve("missing.json");

        assertThrows(NoSuchFileException.class, () -> storage.loadAccounts(path));
    }
}
