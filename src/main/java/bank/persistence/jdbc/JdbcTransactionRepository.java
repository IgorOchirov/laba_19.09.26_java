package bank.persistence.jdbc;

import bank.domain.AccountNumber;
import bank.domain.Transaction;
import bank.domain.TransactionStatus;
import bank.domain.TransactionType;
import bank.persistence.PersistenceException;
import bank.persistence.SqlMoney;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Журнал успешных операций в PostgreSQL.
 *
 * <p>Запись выполняется через переданное соединение, чтобы попасть в ту же
 * транзакцию, что и изменения балансов. Чтение открывает собственное соединение.</p>
 */
public class JdbcTransactionRepository {

    private static final String COLUMNS =
            "id, transaction_type, status, amount, from_account_number,"
                    + " to_account_number, description, created_at";

    private final DataSource dataSource;

    public JdbcTransactionRepository(DataSource dataSource) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        this.dataSource = dataSource;
    }

    /**
     * Вставляет запись журнала в уже открытую транзакцию и возвращает её с
     * сгенерированным id и временем из БД.
     */
    public Transaction insert(
            Connection connection,
            TransactionType type,
            AccountNumber account,
            AccountNumber counterparty,
            double amount,
            TransactionStatus status,
            String description) {
        if (connection == null) {
            throw new IllegalArgumentException("Connection must not be null");
        }
        if (type == null) {
            throw new IllegalArgumentException("Transaction type must not be null");
        }
        if (account == null) {
            throw new IllegalArgumentException("Account must not be null");
        }
        if (type == TransactionType.TRANSFER && counterparty == null) {
            throw new IllegalArgumentException("Transfer requires a counterparty");
        }

        String from = type == TransactionType.DEPOSIT ? null : account.value();
        String to = type == TransactionType.WITHDRAWAL
                ? null
                : (type == TransactionType.TRANSFER ? counterparty.value() : account.value());

        String sql = "INSERT INTO transactions (transaction_type, status, amount,"
                + " from_account_number, to_account_number, description)"
                + " VALUES (?, ?, ?, ?, ?, ?)"
                + " RETURNING id, created_at";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, type.name());
            statement.setString(2, status.name());
            statement.setBigDecimal(3, SqlMoney.toDecimal(amount));
            setNullableString(statement, 4, from);
            setNullableString(statement, 5, to);
            setNullableString(statement, 6, description);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new PersistenceException("Database did not return a journal id");
                }
                long id = resultSet.getLong("id");
                Instant createdAt = readInstant(resultSet, "created_at");
                return new Transaction(
                        id, type, account, amount, status, counterparty, createdAt, description);
            }
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to append the transaction journal: " + failure.getMessage(),
                    failure);
        }
    }

    public List<Transaction> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM transactions ORDER BY created_at, id";
        return query(sql, statement -> {
        });
    }

    public List<Transaction> findByAccount(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        String sql = "SELECT " + COLUMNS + " FROM transactions"
                + " WHERE from_account_number = ? OR to_account_number = ?"
                + " ORDER BY created_at, id";
        return query(sql, statement -> {
            statement.setString(1, number.value());
            statement.setString(2, number.value());
        });
    }

    public double totalAmountForAccount(AccountNumber number) {
        if (number == null) {
            throw new IllegalArgumentException("Account number must not be null");
        }
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions"
                + " WHERE from_account_number = ? OR to_account_number = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, number.value());
            statement.setString(2, number.value());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getBigDecimal(1).doubleValue() : 0;
            }
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to calculate journal total: " + failure.getMessage(), failure);
        }
    }

    public long count() {
        String sql = "SELECT COUNT(*) FROM transactions";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? resultSet.getLong(1) : 0;
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to count journal entries: " + failure.getMessage(), failure);
        }
    }

    private List<Transaction> query(String sql, StatementBinder binder) {
        List<Transaction> result = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            binder.bind(statement);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    result.add(map(resultSet));
                }
            }
            return result;
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to read the transaction journal: " + failure.getMessage(),
                    failure);
        }
    }

    private Transaction map(ResultSet resultSet) throws SQLException {
        long id = resultSet.getLong("id");
        TransactionType type = TransactionType.valueOf(resultSet.getString("transaction_type"));
        TransactionStatus status = TransactionStatus.valueOf(resultSet.getString("status"));
        double amount = SqlMoney.toDouble(resultSet.getBigDecimal("amount"));
        AccountNumber from = readNumber(resultSet.getString("from_account_number"));
        AccountNumber to = readNumber(resultSet.getString("to_account_number"));
        String description = resultSet.getString("description");
        Instant createdAt = readInstant(resultSet, "created_at");

        AccountNumber account;
        AccountNumber counterparty;
        switch (type) {
            case DEPOSIT -> {
                account = to != null ? to : from;
                counterparty = from;
            }
            case WITHDRAWAL -> {
                account = from != null ? from : to;
                counterparty = to;
            }
            case TRANSFER -> {
                account = from != null ? from : to;
                counterparty = to != null && !to.equals(account) ? to : null;
            }
            default -> throw new PersistenceException("Unknown transaction type: " + type);
        }
        if (account == null) {
            throw new PersistenceException(
                    "Journal entry " + id + " has neither sender nor recipient");
        }
        return new Transaction(
                id, type, account, amount, status, counterparty, createdAt, description);
    }

    private static AccountNumber readNumber(String value) {
        return value == null || value.isBlank() ? null : new AccountNumber(value);
    }

    private static Instant readInstant(ResultSet resultSet, String column) throws SQLException {
        OffsetDateTime value = resultSet.getObject(column, OffsetDateTime.class);
        if (value == null) {
            throw new PersistenceException("Column " + column + " must not be null");
        }
        return value.toInstant();
    }

    private static void setNullableString(
            PreparedStatement statement,
            int index,
            String value) throws SQLException {
        if (value == null) {
            statement.setNull(index, java.sql.Types.VARCHAR);
        } else {
            statement.setString(index, value);
        }
    }

    @FunctionalInterface
    private interface StatementBinder {
        void bind(PreparedStatement statement) throws SQLException;
    }
}
