package bank.json;

import bank.dto.AccountDto;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Этапы 5-6: сохранение и чтение счетов в JSON через Jackson.
 */
public class JsonStorage {

    private final ObjectMapper mapper;

    public JsonStorage() {
        this(new ObjectMapper());
    }

    public JsonStorage(ObjectMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper, "Mapper must not be null");
    }

    public void saveAccounts(Path path, List<AccountDto> accounts) throws IOException {
        Objects.requireNonNull(path, "Path must not be null");
        Objects.requireNonNull(accounts, "Accounts must not be null");

        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        mapper.writerWithDefaultPrettyPrinter()
                .writeValue(path.toFile(), accounts);
    }

    public List<AccountDto> loadAccounts(Path path) throws IOException {
        Objects.requireNonNull(path, "Path must not be null");

        if (!Files.exists(path)) {
            throw new NoSuchFileException(path.toString());
        }

        return mapper.readValue(
                path.toFile(),
                new TypeReference<List<AccountDto>>() {
                }
        );
    }
}
