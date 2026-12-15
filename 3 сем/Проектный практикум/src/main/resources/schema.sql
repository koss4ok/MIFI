CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    login TEXT NOT NULL UNIQUE,
    referral_code TEXT NOT NULL UNIQUE,
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS referrals (
    invitee_id INTEGER PRIMARY KEY,
    referrer_id INTEGER NOT NULL,
    created_at TEXT NOT NULL,
    FOREIGN KEY (invitee_id) REFERENCES users (id),
    FOREIGN KEY (referrer_id) REFERENCES users (id),
    CHECK (invitee_id <> referrer_id)
);

CREATE INDEX IF NOT EXISTS idx_referrals_referrer
    ON referrals (referrer_id);

CREATE TABLE IF NOT EXISTS friend_requests (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    sender_id INTEGER NOT NULL,
    receiver_id INTEGER NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('pending', 'accepted', 'rejected', 'cancelled')),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY (sender_id) REFERENCES users (id),
    FOREIGN KEY (receiver_id) REFERENCES users (id),
    CHECK (sender_id <> receiver_id)
);

-- Не более одной открытой заявки на пару пользователей в любом направлении.
CREATE UNIQUE INDEX IF NOT EXISTS uq_friend_requests_pending_pair
    ON friend_requests (min(sender_id, receiver_id), max(sender_id, receiver_id))
    WHERE status = 'pending';

CREATE INDEX IF NOT EXISTS idx_friend_requests_sender_status
    ON friend_requests (sender_id, status);

CREATE INDEX IF NOT EXISTS idx_friend_requests_receiver_status
    ON friend_requests (receiver_id, status);

CREATE TABLE IF NOT EXISTS friendships (
    user_low_id INTEGER NOT NULL,
    user_high_id INTEGER NOT NULL,
    created_at TEXT NOT NULL,
    PRIMARY KEY (user_low_id, user_high_id),
    FOREIGN KEY (user_low_id) REFERENCES users (id),
    FOREIGN KEY (user_high_id) REFERENCES users (id),
    CHECK (user_low_id < user_high_id)
);
