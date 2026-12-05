package bank.ports;

/**
 * Порт репозитория счетов. Собран из узких интерфейсов (ISP):
 * клиент может зависеть только от нужной ему части.
 */
public interface AccountRepository
        extends AccountReader, AccountWriter, AccountDeleter, AccountQuery {
}
