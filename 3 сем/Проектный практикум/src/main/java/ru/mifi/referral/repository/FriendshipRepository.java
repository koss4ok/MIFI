package ru.mifi.referral.repository;

import ru.mifi.referral.model.UserSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class FriendshipRepository {

    public boolean exists(Connection connection, long firstUserId, long secondUserId) throws SQLException {
        long low = Math.min(firstUserId, secondUserId);
        long high = Math.max(firstUserId, secondUserId);
        String sql = "SELECT 1 FROM friendships WHERE user_low_id = ? AND user_high_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, low);
            statement.setLong(2, high);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void insert(Connection connection, long firstUserId, long secondUserId, String createdAt)
            throws SQLException {
        long low = Math.min(firstUserId, secondUserId);
        long high = Math.max(firstUserId, secondUserId);
        String sql = "INSERT OR IGNORE INTO friendships (user_low_id, user_high_id, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, low);
            statement.setLong(2, high);
            statement.setString(3, createdAt);
            statement.executeUpdate();
        }
    }

    public void delete(Connection connection, long firstUserId, long secondUserId) throws SQLException {
        long low = Math.min(firstUserId, secondUserId);
        long high = Math.max(firstUserId, secondUserId);
        String sql = "DELETE FROM friendships WHERE user_low_id = ? AND user_high_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, low);
            statement.setLong(2, high);
            statement.executeUpdate();
        }
    }

    public List<UserSummary> findFriends(Connection connection, long userId) throws SQLException {
        String sql = """
                SELECT u.id, u.login
                FROM friendships f
                JOIN users u ON u.id = CASE
                    WHEN f.user_low_id = ? THEN f.user_high_id
                    ELSE f.user_low_id
                END
                WHERE f.user_low_id = ? OR f.user_high_id = ?
                ORDER BY u.id
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.setLong(2, userId);
            statement.setLong(3, userId);
            try (ResultSet rs = statement.executeQuery()) {
                List<UserSummary> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(new UserSummary(rs.getLong("id"), rs.getString("login")));
                }
                return result;
            }
        }
    }
}
