package ru.mifi.referral.repository;

import ru.mifi.referral.model.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

public final class UserRepository {

    public Optional<User> findById(Connection connection, long id) throws SQLException {
        String sql = "SELECT id, login, referral_code, created_at FROM users WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<User> findByLogin(Connection connection, String login) throws SQLException {
        String sql = "SELECT id, login, referral_code, created_at FROM users WHERE login = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, login);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<User> findByReferralCode(Connection connection, String referralCode) throws SQLException {
        String sql = "SELECT id, login, referral_code, created_at FROM users WHERE referral_code = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, referralCode);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public boolean existsByReferralCode(Connection connection, String referralCode) throws SQLException {
        return findByReferralCode(connection, referralCode).isPresent();
    }

    public long insert(Connection connection, String login, String referralCode, String createdAt) throws SQLException {
        String sql = "INSERT INTO users (login, referral_code, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, login);
            statement.setString(2, referralCode);
            statement.setString(3, createdAt);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Не удалось получить ID созданного пользователя");
    }

    public void insertWithId(Connection connection, long id, String login, String referralCode, String createdAt)
            throws SQLException {
        String sql = "INSERT INTO users (id, login, referral_code, created_at) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setString(2, login);
            statement.setString(3, referralCode);
            statement.setString(4, createdAt);
            statement.executeUpdate();
        }
    }

    public long count(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT COUNT(*) FROM users")) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private User map(ResultSet rs) throws SQLException {
        return new User(
                rs.getLong("id"),
                rs.getString("login"),
                rs.getString("referral_code"),
                rs.getString("created_at")
        );
    }
}
