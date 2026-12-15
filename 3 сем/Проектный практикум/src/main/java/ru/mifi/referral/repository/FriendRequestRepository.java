package ru.mifi.referral.repository;

import ru.mifi.referral.model.FriendRequest;
import ru.mifi.referral.model.FriendRequestStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class FriendRequestRepository {

    private static final String COLUMNS =
            "id, sender_id, receiver_id, status, created_at, updated_at";

    public Optional<FriendRequest> findById(Connection connection, long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM friend_requests WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<FriendRequest> findPendingSameDirection(Connection connection, long senderId, long receiverId)
            throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM friend_requests "
                + "WHERE sender_id = ? AND receiver_id = ? AND status = 'pending'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, senderId);
            statement.setLong(2, receiverId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public Optional<FriendRequest> findPendingReverse(Connection connection, long senderId, long receiverId)
            throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM friend_requests "
                + "WHERE sender_id = ? AND receiver_id = ? AND status = 'pending'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, receiverId);
            statement.setLong(2, senderId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public long insert(Connection connection, long senderId, long receiverId, String createdAt) throws SQLException {
        String sql = "INSERT INTO friend_requests "
                + "(sender_id, receiver_id, status, created_at, updated_at) VALUES (?, ?, 'pending', ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, senderId);
            statement.setLong(2, receiverId);
            statement.setString(3, createdAt);
            statement.setString(4, createdAt);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Не удалось получить ID созданной заявки");
    }

    public void updateStatus(Connection connection, long id, FriendRequestStatus status, String updatedAt)
            throws SQLException {
        String sql = "UPDATE friend_requests SET status = ?, updated_at = ? WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.value());
            statement.setString(2, updatedAt);
            statement.setLong(3, id);
            statement.executeUpdate();
        }
    }

    public List<FriendRequest> findIncomingPending(Connection connection, long receiverId) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM friend_requests "
                + "WHERE receiver_id = ? AND status = 'pending' ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, receiverId);
            return readList(statement);
        }
    }

    public List<FriendRequest> findOutgoing(Connection connection, long senderId) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM friend_requests "
                + "WHERE sender_id = ? ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, senderId);
            return readList(statement);
        }
    }

    private List<FriendRequest> readList(PreparedStatement statement) throws SQLException {
        try (ResultSet rs = statement.executeQuery()) {
            List<FriendRequest> result = new ArrayList<>();
            while (rs.next()) {
                result.add(map(rs));
            }
            return result;
        }
    }

    private FriendRequest map(ResultSet rs) throws SQLException {
        return new FriendRequest(
                rs.getLong("id"),
                rs.getLong("sender_id"),
                rs.getLong("receiver_id"),
                FriendRequestStatus.fromValue(rs.getString("status")),
                rs.getString("created_at"),
                rs.getString("updated_at")
        );
    }
}
