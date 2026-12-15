package ru.mifi.referral.service;

import ru.mifi.referral.api.ApiException;
import ru.mifi.referral.db.Database;
import ru.mifi.referral.model.User;
import ru.mifi.referral.model.UserSummary;
import ru.mifi.referral.repository.ReferralRepository;
import ru.mifi.referral.repository.UserRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class UserService {

    private static final int MAX_LOGIN_LENGTH = 100;
    private static final int MAX_CODE_GENERATION_ATTEMPTS = 100;

    private final Database database;
    private final UserRepository userRepository;
    private final ReferralRepository referralRepository;
    private final ReferralCodeGenerator codeGenerator;

    public UserService(Database database, UserRepository userRepository, ReferralRepository referralRepository,
                       ReferralCodeGenerator codeGenerator) {
        this.database = database;
        this.userRepository = userRepository;
        this.referralRepository = referralRepository;
        this.codeGenerator = codeGenerator;
    }

    public Optional<User> findUser(long userId) {
        return database.execute(connection -> userRepository.findById(connection, userId));
    }

    public RegistrationResult register(String rawLogin, String rawReferralCode) {
        String login = normalizeLogin(rawLogin);
        String referralCode = normalizeReferralCode(rawReferralCode);

        return database.execute(connection -> {
            if (userRepository.findByLogin(connection, login).isPresent()) {
                throw new ApiException(409, "LOGIN_ALREADY_EXISTS",
                        "Пользователь с логином '" + login + "' уже существует");
            }

            Long referrerId = null;
            if (referralCode != null) {
                User referrer = userRepository.findByReferralCode(connection, referralCode)
                        .orElseThrow(() -> new ApiException(400, "UNKNOWN_REFERRAL_CODE",
                                "Реферальный код не найден: " + referralCode));
                referrerId = referrer.id();
            }

            String newCode = generateUniqueCode(connection);
            String now = Instant.now().toString();
            long userId = userRepository.insert(connection, login, newCode, now);

            // Пользователь и реферальная связь создаются в одной транзакции.
            if (referrerId != null) {
                referralRepository.insert(connection, userId, referrerId, now);
            }

            return new RegistrationResult(userId, login, newCode, referrerId);
        });
    }

    public ReferralCodeResult getReferralCode(long userId) {
        return database.execute(connection -> {
            User user = userRepository.findById(connection, userId)
                    .orElseThrow(() -> new ApiException(404, "USER_NOT_FOUND",
                            "Пользователь не найден: " + userId));
            return new ReferralCodeResult(user.id(), user.referralCode());
        });
    }

    public List<UserSummary> getInvitedUsers(long userId) {
        return database.execute(connection -> {
            if (userRepository.findById(connection, userId).isEmpty()) {
                throw new ApiException(404, "USER_NOT_FOUND", "Пользователь не найден: " + userId);
            }
            return referralRepository.findInvitedBy(connection, userId);
        });
    }

    private String normalizeLogin(String rawLogin) {
        if (rawLogin == null) {
            throw new ApiException(400, "INVALID_LOGIN", "Поле login обязательно");
        }
        String login = rawLogin.trim();
        if (login.isEmpty() || login.length() > MAX_LOGIN_LENGTH) {
            throw new ApiException(400, "INVALID_LOGIN",
                    "Логин должен быть непустой строкой длиной до " + MAX_LOGIN_LENGTH + " символов");
        }
        return login;
    }

    private String normalizeReferralCode(String rawReferralCode) {
        if (rawReferralCode == null) {
            return null;
        }
        String code = rawReferralCode.trim();
        return code.isEmpty() ? null : code;
    }

    private String generateUniqueCode(Connection connection) throws SQLException {
        for (int attempt = 0; attempt < MAX_CODE_GENERATION_ATTEMPTS; attempt++) {
            String code = codeGenerator.generate();
            if (!userRepository.existsByReferralCode(connection, code)) {
                return code;
            }
        }
        throw new IllegalStateException("Не удалось сгенерировать уникальный реферальный код");
    }
}
