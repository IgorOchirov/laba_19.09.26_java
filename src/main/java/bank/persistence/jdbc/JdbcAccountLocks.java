package bank.persistence.jdbc;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Блокировки строк accounts через SELECT ... FOR UPDATE.
 *
 * <p>При переводе два счёта блокируются в лексикографическом порядке номеров,
 * чтобы встречные переводы не образовывали deadlock.</p>
 */
final class JdbcAccountLocks {

    private JdbcAccountLocks() {
    }

    static Optional<BankAccount> lockOne(Connection connection, AccountNumber number)
            throws SQLException {
        String sql = "SELECT " + AccountSqlMapper.COLUMNS
                + " FROM accounts WHERE account_number = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, number.value());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(AccountSqlMapper.map(resultSet))
                        : Optional.empty();
            }
        }
    }

    static Map<AccountNumber, BankAccount> lockTwo(
            Connection connection,
            AccountNumber first,
            AccountNumber second) throws SQLException {
        String sql = "SELECT " + AccountSqlMapper.COLUMNS
                + " FROM accounts WHERE account_number IN (?, ?)"
                + " ORDER BY account_number FOR UPDATE";
        Map<AccountNumber, BankAccount> result = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, first.value());
            statement.setString(2, second.value());
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    BankAccount account = AccountSqlMapper.map(resultSet);
                    result.put(account.getNumber(), account);
                }
            }
        }
        return result;
    }
}
