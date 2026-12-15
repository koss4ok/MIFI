package ru.mifi.referral.db;

import ru.mifi.referral.repository.UserRepository;

import java.sql.PreparedStatement;
import java.time.Instant;

public final class DemoDataSeeder {

    private static final String[][] DEMO_USERS = {
            {"1", "user1", "DEMO0001"},
            {"2", "user2", "DEMO0002"},
            {"3", "user3", "DEMO0003"},
            {"4", "user4", "DEMO0004"},
            {"5", "user5", "DEMO0005"}
    };

    private final Database database;
    private final UserRepository userRepository;

    public DemoDataSeeder(Database database, UserRepository userRepository) {
        this.database = database;
        this.userRepository = userRepository;
    }

    public boolean seed() {
        return database.execute(connection -> {
            if (userRepository.count(connection) > 0) {
                return false;
            }
            String now = Instant.now().toString();
            String sql = "INSERT INTO users (id, login, referral_code, created_at) VALUES (?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (String[] demoUser : DEMO_USERS) {
                    statement.setLong(1, Long.parseLong(demoUser[0]));
                    statement.setString(2, demoUser[1]);
                    statement.setString(3, demoUser[2]);
                    statement.setString(4, now);
                    statement.addBatch();
                }
                statement.executeBatch();
            }
            return true;
        });
    }
}
