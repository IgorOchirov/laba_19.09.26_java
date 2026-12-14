package bank.persistence.jdbc;

import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.persistence.PersistenceException;
import bank.ports.AccountRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC-адаптер порта {@link AccountRepository}.
 *
 * <p>Контракт порта сохранён: прикладной слой не знает про JDBC. Один
 * {@code Connection} живёт только внутри одного вызова; общий Connection между
 * потоками не используется.</p>
 */
public class JdbcAccountRepository implements AccountRepository {

    private static final String FIND_BY_NUMBER_SQL =
            "SELECT " + AccountSqlMapper.COLUMNS
                    + " FROM accounts WHERE account_number = ?";

    private static final String FIND_ALL_SQL =
            "SELECT " + AccountSqlMapper.COLUMNS + " FROM accounts ORDER BY id";

    private static final String UPSERT_SQL =
            "INSERT INTO accounts (account_number, owner, account_type, balance,"
                    + " credit_limit, minimum_balance, closed)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?)"
                    + " ON CONFLICT (account_number) DO UPDATE SET"
                    + " owner = EXCLUDED.owner,"
                    + " account_type = EXCLUDED.account_type,"
                    + " balance = EXCLUDED.balance,"
                    + " credit_limit = EXCLUDED.credit_limit,"
                    + " minimum_balance = EXCLUDED.minimum_balance,"
                    + " closed = EXCLUDED.closed,"
                    + " updated_at = now(),"
                    + " version = accounts.version + 1";

    private static final String SOFT_CLOSE_SQL =
            "UPDATE accounts SET closed = TRUE, updated_at = now(),"
                    + " version = version + 1"
                    + " WHERE account_number = ? AND closed = FALSE";

    private static final String TOTAL_BALANCE_SQL =
            "SELECT COALESCE(SUM(balance), 0) FROM accounts";

    private final DataSource dataSource;

    public JdbcAccountRepository(DataSource dataSource) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        this.dataSource = dataSource;
    }

    @Override
    public Optional<BankAccount> findById(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_NUMBER_SQL)) {
            statement.setString(1, number.value());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(AccountSqlMapper.map(resultSet))
                        : Optional.empty();
            }
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to find account " + number.value()
                            + ". Database connection or SQL error, not a missing account.",
                    failure);
        }
    }

    @Override
    public void save(BankAccount account) {
        if (account == null) {
            throw new IllegalArgumentException("Account must not be null");
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPSERT_SQL)) {
            AccountSqlMapper.bindForUpsert(statement, account);
            statement.executeUpdate();
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to save account " + account.getNumber().value()
                            + ": " + failure.getMessage(),
                    failure);
        }
    }

    @Override
    public boolean deleteById(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(SOFT_CLOSE_SQL)) {
            statement.setString(1, number.value());
            return statement.executeUpdate() == 1;
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to close account " + number.value()
                            + ": " + failure.getMessage(),
                    failure);
        }
    }

    @Override
    public List<BankAccount> findAll() {
        List<BankAccount> result = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(FIND_ALL_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                result.add(AccountSqlMapper.map(resultSet));
            }
            return result;
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to list accounts: " + failure.getMessage(), failure);
        }
    }

    /**
     * Сумма балансов всех счетов, включая закрытые: закрытие не означает
     * исчезновение денег из истории.
     */
    public double totalBalance() {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(TOTAL_BALANCE_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return 0;
            }
            return resultSet.getBigDecimal(1).doubleValue();
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to calculate total balance: " + failure.getMessage(), failure);
        }
    }
}
