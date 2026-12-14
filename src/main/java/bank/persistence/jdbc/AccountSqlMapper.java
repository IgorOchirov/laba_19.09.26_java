package bank.persistence.jdbc;

import bank.domain.AccountNumber;
import bank.domain.AccountType;
import bank.domain.BankAccount;
import bank.domain.CreditAccount;
import bank.domain.DebitAccount;
import bank.domain.SavingsAccount;
import bank.persistence.PersistenceException;
import bank.persistence.SqlMoney;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Общее отображение строки accounts в доменный счёт и обратно.
 * Используется репозиторием и транзакционными сценариями.
 */
public final class AccountSqlMapper {

    public static final String COLUMNS =
            "account_number, owner, account_type, balance, credit_limit, "
                    + "minimum_balance, closed";

    private AccountSqlMapper() {
    }

    public static BankAccount map(ResultSet resultSet) throws SQLException {
        AccountNumber number = new AccountNumber(resultSet.getString("account_number"));
        String owner = resultSet.getString("owner");
        AccountType type = AccountType.valueOf(resultSet.getString("account_type"));
        double balance = SqlMoney.toDouble(resultSet.getBigDecimal("balance"));
        boolean closed = resultSet.getBoolean("closed");

        return switch (type) {
            case DEBIT -> DebitAccount.restore(number, owner, balance, closed);
            case CREDIT -> CreditAccount.restore(
                    number,
                    owner,
                    balance,
                    requiredAmount(resultSet, "credit_limit", number),
                    closed);
            case SAVINGS -> SavingsAccount.restore(
                    number,
                    owner,
                    balance,
                    requiredAmount(resultSet, "minimum_balance", number),
                    closed);
        };
    }

    public static AccountType typeOf(BankAccount account) {
        if (account instanceof CreditAccount) {
            return AccountType.CREDIT;
        }
        if (account instanceof SavingsAccount) {
            return AccountType.SAVINGS;
        }
        if (account instanceof DebitAccount) {
            return AccountType.DEBIT;
        }
        throw new IllegalArgumentException(
                "Unsupported account type: " + account.getClass().getName());
    }

    /**
     * Заполняет параметры INSERT ... ON CONFLICT для save().
     */
    public static void bindForUpsert(PreparedStatement statement, BankAccount account)
            throws SQLException {
        AccountType type = typeOf(account);
        statement.setString(1, account.getNumber().value());
        statement.setString(2, account.getOwner());
        statement.setString(3, type.name());
        statement.setBigDecimal(4, SqlMoney.toDecimal(account.getBalance()));

        if (type == AccountType.CREDIT) {
            statement.setBigDecimal(5, SqlMoney.toDecimal(((CreditAccount) account).getCreditLimit()));
        } else {
            statement.setNull(5, Types.NUMERIC);
        }

        if (type == AccountType.SAVINGS) {
            statement.setBigDecimal(6, SqlMoney.toDecimal(((SavingsAccount) account).getMinimumBalance()));
        } else {
            statement.setNull(6, Types.NUMERIC);
        }

        statement.setBoolean(7, account.isClosed());
    }

    public static int updateBalance(Connection connection, BankAccount account)
            throws SQLException {
        String sql = "UPDATE accounts SET balance = ?, updated_at = now(), "
                + "version = version + 1 WHERE account_number = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, SqlMoney.toDecimal(account.getBalance()));
            statement.setString(2, account.getNumber().value());
            return statement.executeUpdate();
        }
    }

    public static void requireSingleRow(int updated, AccountNumber number) {
        if (updated != 1) {
            throw new PersistenceException(
                    "Expected to update exactly one account row for "
                            + number.value() + ", but updated " + updated);
        }
    }

    private static double requiredAmount(
            ResultSet resultSet,
            String column,
            AccountNumber number) throws SQLException {
        java.math.BigDecimal value = resultSet.getBigDecimal(column);
        if (value == null) {
            throw new PersistenceException(
                    "Column " + column + " is null for account " + number.value()
                            + "; the database constraint is violated");
        }
        return SqlMoney.toDouble(value);
    }
}
