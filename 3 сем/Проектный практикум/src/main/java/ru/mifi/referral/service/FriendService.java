package ru.mifi.referral.service;

import ru.mifi.referral.api.ApiException;
import ru.mifi.referral.db.Database;
import ru.mifi.referral.model.FriendRequest;
import ru.mifi.referral.model.FriendRequestStatus;
import ru.mifi.referral.model.UserSummary;
import ru.mifi.referral.repository.FriendRequestRepository;
import ru.mifi.referral.repository.FriendshipRepository;
import ru.mifi.referral.repository.UserRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

public final class FriendService {

    private final Database database;
    private final UserRepository userRepository;
    private final FriendRequestRepository requestRepository;
    private final FriendshipRepository friendshipRepository;

    public FriendService(Database database, UserRepository userRepository,
                         FriendRequestRepository requestRepository, FriendshipRepository friendshipRepository) {
        this.database = database;
        this.userRepository = userRepository;
        this.requestRepository = requestRepository;
        this.friendshipRepository = friendshipRepository;
    }

    public FriendRequest sendRequest(long senderId, long receiverId) {
        if (senderId == receiverId) {
            throw new ApiException(400, "SELF_REQUEST", "Нельзя отправить заявку самому себе");
        }

        return database.execute(connection -> {
            if (userRepository.findById(connection, receiverId).isEmpty()) {
                throw new ApiException(404, "USER_NOT_FOUND", "Получатель не найден: " + receiverId);
            }

            if (friendshipRepository.exists(connection, senderId, receiverId)) {
                throw new ApiException(409, "ALREADY_FRIENDS", "Пользователи уже являются друзьями");
            }

            var existing = requestRepository.findPendingSameDirection(connection, senderId, receiverId);
            if (existing.isPresent()) {
                // Повторная отправка уже открытой заявки идемпотентна.
                return existing.get();
            }

            if (requestRepository.findPendingReverse(connection, senderId, receiverId).isPresent()) {
                throw new ApiException(409, "REVERSE_REQUEST_EXISTS",
                        "У другого пользователя уже есть открытая встречная заявка");
            }

            String now = Instant.now().toString();
            long id = requestRepository.insert(connection, senderId, receiverId, now);
            return new FriendRequest(id, senderId, receiverId, FriendRequestStatus.PENDING, now, now);
        });
    }

    public List<FriendRequest> getIncomingPending(long userId) {
        return database.execute(connection -> requestRepository.findIncomingPending(connection, userId));
    }

    public List<FriendRequest> getOutgoing(long userId) {
        return database.execute(connection -> requestRepository.findOutgoing(connection, userId));
    }

    public FriendRequest accept(long userId, long requestId) {
        return database.execute(connection -> {
            FriendRequest request = requireRequest(connection, requestId);

            if (request.receiverId() != userId) {
                throw new ApiException(403, "FORBIDDEN", "Принять заявку может только её получатель");
            }

            if (request.status() == FriendRequestStatus.ACCEPTED) {
                return request;
            }
            if (request.status() != FriendRequestStatus.PENDING) {
                throw new ApiException(409, "INVALID_REQUEST_STATE",
                        "Нельзя принять заявку в статусе " + request.status().value());
            }

            String now = Instant.now().toString();
            requestRepository.updateStatus(connection, requestId, FriendRequestStatus.ACCEPTED, now);
            friendshipRepository.insert(connection, request.senderId(), request.receiverId(), now);
            return new FriendRequest(request.id(), request.senderId(), request.receiverId(),
                    FriendRequestStatus.ACCEPTED, request.createdAt(), now);
        });
    }

    public FriendRequest reject(long userId, long requestId) {
        return database.execute(connection -> {
            FriendRequest request = requireRequest(connection, requestId);

            if (request.receiverId() != userId) {
                throw new ApiException(403, "FORBIDDEN", "Отклонить заявку может только её получатель");
            }

            if (request.status() == FriendRequestStatus.REJECTED) {
                return request;
            }
            if (request.status() != FriendRequestStatus.PENDING) {
                throw new ApiException(409, "INVALID_REQUEST_STATE",
                        "Нельзя отклонить заявку в статусе " + request.status().value());
            }

            String now = Instant.now().toString();
            requestRepository.updateStatus(connection, requestId, FriendRequestStatus.REJECTED, now);
            return new FriendRequest(request.id(), request.senderId(), request.receiverId(),
                    FriendRequestStatus.REJECTED, request.createdAt(), now);
        });
    }

    public FriendRequest cancel(long userId, long requestId) {
        return database.execute(connection -> {
            FriendRequest request = requireRequest(connection, requestId);

            if (request.senderId() != userId) {
                throw new ApiException(403, "FORBIDDEN", "Отменить заявку может только её отправитель");
            }

            if (request.status() == FriendRequestStatus.CANCELLED) {
                return request;
            }
            if (request.status() != FriendRequestStatus.PENDING) {
                throw new ApiException(409, "INVALID_REQUEST_STATE",
                        "Нельзя отменить заявку в статусе " + request.status().value());
            }

            String now = Instant.now().toString();
            requestRepository.updateStatus(connection, requestId, FriendRequestStatus.CANCELLED, now);
            return new FriendRequest(request.id(), request.senderId(), request.receiverId(),
                    FriendRequestStatus.CANCELLED, request.createdAt(), now);
        });
    }

    public List<UserSummary> getFriends(long userId) {
        return database.execute(connection -> friendshipRepository.findFriends(connection, userId));
    }

    public void removeFriend(long userId, long friendId) {
        if (userId == friendId) {
            throw new ApiException(400, "INVALID_FRIEND_ID", "Нельзя удалить из друзей самого себя");
        }
        database.execute(connection -> {
            if (userRepository.findById(connection, friendId).isEmpty()) {
                throw new ApiException(404, "USER_NOT_FOUND", "Пользователь не найден: " + friendId);
            }
            friendshipRepository.delete(connection, userId, friendId);
            return null;
        });
    }

    private FriendRequest requireRequest(Connection connection, long requestId) throws SQLException {
        return requestRepository.findById(connection, requestId)
                .orElseThrow(() -> new ApiException(404, "REQUEST_NOT_FOUND",
                        "Заявка не найдена: " + requestId));
    }
}
