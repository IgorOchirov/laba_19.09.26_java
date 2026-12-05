package bank.files;

import bank.domain.TransactionStatus;
import bank.dto.TransactionDto;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Этап 3: импорт транзакций из текстового файла.
 * Политика для некорректной строки — понятное исключение с номером строки.
 */
public class TransactionFileImporter {

    private static final String HEADER_PREFIX = "id;";

    public List<TransactionDto> load(Path path) throws IOException {
        Objects.requireNonNull(path, "Path must not be null");

        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        List<TransactionDto> result = new ArrayList<>();

        for (int index = 0; index < lines.size(); index++) {
            String line = lines.get(index);
            if (index == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            line = line.trim();

            if (line.isEmpty()) {
                continue;
            }
            if (index == 0 && line.startsWith(HEADER_PREFIX)) {
                continue;
            }

            result.add(parseLine(line, index + 1));
        }

        return result;
    }

    /**
     * Этап 4: статистика без readAllLines() — файл читается потоково.
     */
    public long countSuccessful(Path path) throws IOException {
        Objects.requireNonNull(path, "Path must not be null");

        try (Stream<String> lines = Files.lines(path, StandardCharsets.UTF_8)) {
            return lines
                    .filter(line -> line.contains("SUCCESS"))
                    .count();
        }
    }

    private TransactionDto parseLine(String line, int lineNumber) {
        String[] parts = line.split(";", -1);
        if (parts.length != 5) {
            throw new IllegalArgumentException(
                    "Invalid line " + lineNumber + ": expected 5 fields but got " + parts.length);
        }

        try {
            long id = Long.parseLong(parts[0].trim());
            String from = parts[1].trim();
            String to = parts[2].trim();
            double amount = Double.parseDouble(parts[3].trim());
            String status = TransactionStatus.valueOf(parts[4].trim()).name();
            return new TransactionDto(id, from, to, amount, status);
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException(
                    "Invalid line " + lineNumber + ": " + line, failure);
        }
    }
}
