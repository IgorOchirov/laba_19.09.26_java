package bank;

import bank.domain.AccountNumber;
import bank.domain.DebitAccount;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import bank.dto.AccountDto;
import bank.dto.TransactionDto;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Этап 1: DTO отделены от доменной модели.
 */
class DtoTest {

    @Test
    void accountDtoMapsDomainFields() {
        DebitAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 1_500);

        AccountDto dto = AccountDto.fromDomain(account);

        assertAll(
                () -> assertEquals("1111111111", dto.number()),
                () -> assertEquals("Иванов", dto.owner()),
                () -> assertEquals(1_500, dto.balance(), 0.0001),
                () -> assertEquals("DebitAccount", dto.type())
        );
    }

    @Test
    void accountDtoIsNotTheDomainObject() {
        DebitAccount account = new DebitAccount(
                new AccountNumber("1111111111"), "Иванов", 1_500);

        AccountDto dto = AccountDto.fromDomain(account);

        assertAll(
                () -> assertNotEquals(account, dto),
                () -> assertEquals(account.getBalance(), dto.balance(), 0.0001)
        );
    }

    @Test
    void transactionDtoMapsDomainFields() {
        Transaction transaction = new Transaction(
                7L,
                TransactionType.TRANSFER,
                new AccountNumber("1111111111"),
                1_000,
                TransactionStatus.SUCCESS
        );

        TransactionDto dto = TransactionDto.fromDomain(transaction);

        assertAll(
                () -> assertEquals(7L, dto.id()),
                () -> assertEquals("1111111111", dto.from()),
                () -> assertEquals("", dto.to()),
                () -> assertEquals(1_000, dto.amount(), 0.0001),
                () -> assertEquals("SUCCESS", dto.status())
        );
    }

    @Test
    void transactionDtoCanCarryExplicitCounterparty() {
        Transaction transaction = new Transaction(
                7L,
                TransactionType.TRANSFER,
                new AccountNumber("1111111111"),
                1_000,
                TransactionStatus.SUCCESS
        );

        TransactionDto dto = TransactionDto.fromDomain(
                transaction, "1111111111", "2222222222");

        assertAll(
                () -> assertEquals("1111111111", dto.from()),
                () -> assertEquals("2222222222", dto.to())
        );
    }

    @Test
    void nullDomainObjectsAreRejected() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> AccountDto.fromDomain(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> TransactionDto.fromDomain(null))
        );
    }
}
