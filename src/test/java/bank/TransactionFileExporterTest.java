package bank;

import bank.domain.AccountNumber;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import bank.dto.TransactionDto;
import bank.files.TransactionFileExporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Этап 2: экспорт транзакций в текстовый файл.
 */
class TransactionFileExporterTest {

    @TempDir
    Path tempDir;

    @Test
    void createsFileAndParentDirectories() throws IOException {
        Path path = tempDir.resolve("nested").resolve("dir").resolve("transactions.csv");
        List<TransactionDto> transactions = List.of(
                new TransactionDto(1, "1111111111", "2222222222", 1_000.0, "SUCCESS"),
                new TransactionDto(2, "2222222222", "1111111111", 250.5, "REJECTED")
        );

        new TransactionFileExporter().exportDtos(path, transactions);

        assertAll(
                () -> assertTrue(Files.exists(path)),
                () -> assertTrue(Files.isDirectory(path.getParent()))
        );

        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        assertAll(
                () -> assertEquals("id;from;to;amount;status", lines.get(0)),
                () -> assertEquals("1;1111111111;2222222222;1000.0;SUCCESS", lines.get(1)),
                () -> assertEquals("2;2222222222;1111111111;250.5;REJECTED", lines.get(2))
        );
    }

    @Test
    void exportsDomainTransactionsWithoutToStringContract() throws IOException {
        Path path = tempDir.resolve("domain.csv");
        Transaction transaction = new Transaction(
                5L,
                TransactionType.TRANSFER,
                new AccountNumber("1111111111"),
                1_000,
                TransactionStatus.SUCCESS
        );

        new TransactionFileExporter().export(path, List.of(transaction));

        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        assertAll(
                () -> assertEquals(2, lines.size()),
                () -> assertEquals("5;1111111111;;1000.0;SUCCESS", lines.get(1))
        );
    }

    @Test
    void writesOnlyHeaderForEmptyList() throws IOException {
        Path path = tempDir.resolve("empty.csv");

        new TransactionFileExporter().exportDtos(path, List.of());

        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        assertAll(
                () -> assertEquals(1, lines.size()),
                () -> assertEquals("id;from;to;amount;status", lines.get(0))
        );
    }
}
