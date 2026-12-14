package bank.concurrent.pool;

import java.util.Objects;

/**
 * Результат одной части асинхронного отчёта. Если вычисление упало, значение
 * остаётся {@code null}, а ошибка сохраняется отдельно. Ноль вместо
 * недоступного баланса не подставляется.
 */
public record ReportPart<T>(T value, String error) {

    public ReportPart {
        if (value == null && (error == null || error.isBlank())) {
            throw new IllegalArgumentException(
                    "Either value or error must be present");
        }
        if (value != null && error != null) {
            throw new IllegalArgumentException(
                    "Value and error are mutually exclusive");
        }
    }

    public static <T> ReportPart<T> success(T value) {
        return new ReportPart<>(Objects.requireNonNull(value), null);
    }

    public static <T> ReportPart<T> failure(String error) {
        return new ReportPart<>(null, Objects.requireNonNull(error));
    }

    public boolean present() {
        return value != null;
    }

    public String errorOrEmpty() {
        return error == null ? "" : error;
    }
}
