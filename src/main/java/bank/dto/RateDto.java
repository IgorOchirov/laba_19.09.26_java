package bank.dto;

/**
 * Этап 9: DTO ответа внешнего сервиса курсов валют.
 */
public record RateDto(
        String currency,
        double value) {
}
