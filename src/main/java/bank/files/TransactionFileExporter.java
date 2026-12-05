package bank.files;

import bank.domain.Transaction;
import bank.dto.TransactionDto;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Этап 2: экспорт транзакций в текстовый файл.
 * Формат: id;from;to;amount;status
 */
public class TransactionFileExporter {

    public static final String HEADER = "id;from;to;amount;status";

    public void export(Path path, List<Transaction> transactions) throws IOException {
        Objects.requireNonNull(transactions, "Transactions must not be null");
        List<TransactionDto> dtos = transactions.stream()
                .map(TransactionDto::fromDomain)
                .toList();
        exportDtos(path, dtos);
    }

    public void exportDtos(Path path, List<TransactionDto> transactions) throws IOException {
        Objects.requireNonNull(path, "Path must not be null");
        Objects.requireNonNull(transactions, "Transactions must not be null");

        createParentDirectories(path);

        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        transactions.stream()
                .map(TransactionFileExporter::toLine)
                .forEach(lines::add);

        Files.write(path, lines, StandardCharsets.UTF_8);
    }

    private static void createParentDirectories(Path path) throws IOException {
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
    }

    private static String toLine(TransactionDto transaction) {
        return transaction.id()
                + ";" + safe(transaction.from())
                + ";" + safe(transaction.to())
                + ";" + transaction.amount()
                + ";" + safe(transaction.status());
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
