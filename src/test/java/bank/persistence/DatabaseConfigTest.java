package bank.persistence;

import bank.persistence.config.DatabaseConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseConfigTest {

    @Test
    void describeDoesNotLeakPassword() {
        DatabaseConfig config = new DatabaseConfig(
                "jdbc:postgresql://localhost:55432/bank", "bank", "super-secret");

        assertAll(
                () -> assertTrue(config.describe().contains("localhost:55432")),
                () -> assertFalse(config.describe().contains("super-secret")),
                () -> assertTrue(config.toString().contains("***"))
        );
    }

    @Test
    void rejectsBlankConnectionParts() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new DatabaseConfig(" ", "bank", "bank")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new DatabaseConfig("jdbc:postgresql://localhost/bank", " ", "bank")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new DatabaseConfig("jdbc:postgresql://localhost/bank", "bank", null))
        );
    }

    @Test
    void fromEnvironmentFallsBackToTrainingDefaults() {
        DatabaseConfig config = DatabaseConfig.fromEnvironment();
        assertAll(
                () -> assertTrue(config.url().startsWith("jdbc:postgresql://")),
                () -> assertFalse(config.user().isBlank())
        );
    }

    @Test
    void withUrlKeepsCredentials() {
        DatabaseConfig config = new DatabaseConfig("jdbc:postgresql://a/bank", "bank", "pw");
        DatabaseConfig changed = config.withUrl("jdbc:postgresql://b/bank");
        assertEquals("jdbc:postgresql://b/bank", changed.url());
        assertEquals("bank", changed.user());
        assertEquals("pw", changed.password());
    }
}
