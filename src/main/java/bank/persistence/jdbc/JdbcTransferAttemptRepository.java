package bank.persistence.jdbc;

import bank.domain.AccountNumber;
import bank.domain.TransactionStatus;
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
 * Отдельная история неуспешных попыток перевода. Пишется после rollback
 * основной транзакции, поэтому отказ никогда не выглядит как успешная операция.
 */
public class JdbcTransferAttemptRepository {

    public record TransferAttempt(
            Long id,
            AccountNumber from,
            AccountNumber to,
            double amount,
            TransactionStatus status,
            String reason,
            Instant createdAt) {
    }

    private final DataSource dataSource;

    public JdbcTransferAttemptRepository(DataSource dataSource) {
        if (dataSource == null) {
            throw new IllegalArgumentException("Data source must not be null");
        }
        this.dataSource = dataSource;
    }

    public void record(
            AccountNumber from,
            AccountNumber to,
            double amount,
            TransactionStatus status,
            String reason) {
        if (status != TransactionStatus.REJECTED && status != TransactionStatus.ERROR) {
            throw new IllegalArgumentException(
                    "Attempt status must be REJECTED or ERROR, but was " + status);
        }
        String sql = "INSERT INTO transfer_attempts (from_account_number,"
                + " to_account_number, amount, status, reason)"
                + " VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            setNullable(statement, 1, from);
            setNullable(statement, 2, to);
            statement.setBigDecimal(3, SqlMoney.toDecimal(amount));
            statement.setString(4, status.name());
            statement.setString(5, truncate(reason));
            statement.executeUpdate();
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to record a transfer attempt: " + failure.getMessage(),
                    failure);
        }
    }

    public List<TransferAttempt> findAll() {
        String sql = "SELECT id, from_account_number, to_account_number, amount,"
                + " status, reason, created_at FROM transfer_attempts"
                + " ORDER BY created_at, id";
        List<TransferAttempt> result = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                result.add(new TransferAttempt(
                        resultSet.getLong("id"),
                        readNumber(resultSet.getString("from_account_number")),
                        readNumber(resultSet.getString("to_account_number")),
                        resultSet.getBigDecimal("amount").doubleValue(),
                        TransactionStatus.valueOf(resultSet.getString("status")),
                        resultSet.getString("reason"),
                        resultSet.getObject("created_at", OffsetDateTime.class).toInstant()));
            }
            return result;
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to read transfer attempts: " + failure.getMessage(), failure);
        }
    }

    public long countByStatus(TransactionStatus status) {
        String sql = "SELECT COUNT(*) FROM transfer_attempts WHERE status = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0;
            }
        } catch (SQLException failure) {
            throw new PersistenceException(
                    "Failed to count transfer attempts: " + failure.getMessage(), failure);
        }
    }

    private static void setNullable(
            PreparedStatement statement,
            int index,
            AccountNumber number) throws SQLException {
        if (number == null) {
            statement.setNull(index, java.sql.Types.VARCHAR);
        } else {
            statement.setString(index, number.value());
        }
    }

    private static AccountNumber readNumber(String value) {
        return value == null || value.isBlank() ? null : new AccountNumber(value);
    }

    private static String truncate(String value) {
        String safe = value == null || value.isBlank() ? "Rejected" : value;
        return safe.length() <= 500 ? safe : safe.substring(0, 500);
    }
}
