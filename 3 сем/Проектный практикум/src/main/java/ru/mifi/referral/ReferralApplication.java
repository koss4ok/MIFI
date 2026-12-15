package ru.mifi.referral;

import ru.mifi.referral.api.ApiServer;
import ru.mifi.referral.db.Database;
import ru.mifi.referral.db.DemoDataSeeder;
import ru.mifi.referral.repository.FriendRequestRepository;
import ru.mifi.referral.repository.FriendshipRepository;
import ru.mifi.referral.repository.ReferralRepository;
import ru.mifi.referral.repository.UserRepository;
import ru.mifi.referral.service.FriendService;
import ru.mifi.referral.service.ReferralCodeGenerator;
import ru.mifi.referral.service.UserService;

public final class ReferralApplication implements AutoCloseable {

    private final Database database;
    private final UserRepository userRepository;
    private final UserService userService;
    private final FriendService friendService;
    private final ApiServer apiServer;

    public ReferralApplication(String dbPath) {
        this.database = new Database(dbPath);
        this.database.initialize();

        this.userRepository = new UserRepository();
        ReferralRepository referralRepository = new ReferralRepository();
        FriendRequestRepository requestRepository = new FriendRequestRepository();
        FriendshipRepository friendshipRepository = new FriendshipRepository();

        this.userService = new UserService(database, userRepository, referralRepository, new ReferralCodeGenerator());
        this.friendService = new FriendService(database, userRepository, requestRepository, friendshipRepository);
        this.apiServer = new ApiServer(userService, friendService);
    }

    public boolean seedDemoData() {
        return new DemoDataSeeder(database, userRepository).seed();
    }

    public void start(int port) {
        apiServer.start(port);
    }

    public int port() {
        return apiServer.port();
    }

    @Override
    public void close() {
        apiServer.stop();
        database.close();
    }
}
