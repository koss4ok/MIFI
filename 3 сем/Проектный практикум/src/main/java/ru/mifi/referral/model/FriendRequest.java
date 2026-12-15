package ru.mifi.referral.model;

public record FriendRequest(
        long id,
        long senderId,
        long receiverId,
        FriendRequestStatus status,
        String createdAt,
        String updatedAt
) {
}
