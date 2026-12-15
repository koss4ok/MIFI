package ru.mifi.referral.repository;

import ru.mifi.referral.model.UserSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ReferralRepository {

    public void insert(Connection connection, long inviteeId, long referrerId, String createdAt) throws SQLException {
        String sql = "INSERT INTO referrals (invitee_id, referrer_id, created_at) VALUES (?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, inviteeId);
            statement.setLong(2, referrerId);
            statement.setString(3, createdAt);
            statement.executeUpdate();
        }
    }

    public List<UserSummary> findInvitedBy(Connection connection, long referrerId) throws SQLException {
        String sql = """
                SELECT u.id, u.login
                FROM referrals r
                JOIN users u ON u.id = r.invitee_id
                WHERE r.referrer_id = ?
                ORDER BY u.id
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, referrerId);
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
