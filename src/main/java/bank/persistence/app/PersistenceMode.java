package bank.persistence.app;

/**
 * Режим хранения, выбираемый в точке сборки приложения.
 */
public enum PersistenceMode {
    JDBC,
    JPA;

    public static PersistenceMode parse(String value) {
        if (value == null || value.isBlank()) {
            return JDBC;
        }
        return switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "jdbc" -> JDBC;
            case "jpa", "hibernate" -> JPA;
            default -> throw new IllegalArgumentException(
                    "Unknown persistence mode: " + value + ". Use jdbc or jpa.");
        };
    }
}
