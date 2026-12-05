package bank;

import bank.dto.TransactionDto;
import bank.files.TransactionFileImporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этапы 3-4: импорт файла и потоковая статистика.
 */
class TransactionFileImporterTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsTransactionsAndSkipsHeader() throws IOException {
        Path path = writeCsv(
                "id;from;to;amount;status",
                "1;1111111111;2222222222;1000.0;SUCCESS",
                "2;2222222222;1111111111;250.5;REJECTED"
        );

        List<TransactionDto> loaded = new TransactionFileImporter().load(path);

        assertAll(
                () -> assertEquals(2, loaded.size()),
                () -> assertEquals(
                        new TransactionDto(1, "1111111111", "2222222222", 1_000.0, "SUCCESS"),
                        loaded.get(0)),
                () -> assertEquals(
                        new TransactionDto(2, "2222222222", "1111111111", 250.5, "REJECTED"),
                        loaded.get(1))
        );
    }

    @Test
    void skipsBlankLines() throws IOException {
        Path path = writeCsv(
                "id;from;to;amount;status",
                "",
                "1;1111111111;2222222222;1000.0;SUCCESS",
                "   "
        );

        List<TransactionDto> loaded = new TransactionFileImporter().load(path);

        assertEquals(1, loaded.size());
    }

    @Test
    void invalidLineFailsWithLineNumber() throws IOException {
        Path path = writeCsv(
                "id;from;to;amount;status",
                "1;1111111111;2222222222;not-a-number;SUCCESS"
        );
        TransactionFileImporter importer = new TransactionFileImporter();

        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class, () -> importer.load(path));

        assertAll(
                () -> assertTrue(failure.getMessage().contains("2")),
                () -> assertTrue(failure.getMessage().contains("Invalid line"))
        );
    }

    @Test
    void invalidStatusFailsWithLineNumber() throws IOException {
        Path path = writeCsv(
                "id;from;to;amount;status",
                "1;1111111111;2222222222;1000.0;UNKNOWN"
        );
        TransactionFileImporter importer = new TransactionFileImporter();

        IllegalArgumentException failure = assertThrows(
                IllegalArgumentException.class, () -> importer.load(path));

        assertTrue(failure.getMessage().contains("2"));
    }

    @Test
    void countsSuccessfulTransactionsWithoutReadAllLines() throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("id;from;to;amount;status");
        for (int i = 1; i <= 10_000; i++) {
            String status = i % 2 == 0 ? "SUCCESS" : "REJECTED";
            lines.add(i + ";1111111111;2222222222;1.0;" + status);
        }
        Path path = tempDir.resolve("large.csv");
        Files.write(path, lines, StandardCharsets.UTF_8);

        long successful = new TransactionFileImporter().countSuccessful(path);

        assertEquals(5_000, successful);
    }

    private Path writeCsv(String... lines) throws IOException {
        Path path = tempDir.resolve("transactions.csv");
        Files.write(path, List.of(lines), StandardCharsets.UTF_8);
        return path;
    }
}
