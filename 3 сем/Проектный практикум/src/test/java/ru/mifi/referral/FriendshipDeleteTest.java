package ru.mifi.referral;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FriendshipDeleteTest extends ApiTestSupport {

    private long makeFriends(long senderId, long receiverId) {
        ApiResponse created = post("/api/friend-requests", senderId, obj("receiverId", receiverId));
        assertEquals(200, created.status());
        long id = created.body().get("id").asLong();
        ApiResponse accepted = post("/api/friend-requests/" + id + "/accept", receiverId, null);
        assertEquals(200, accepted.status());
        return id;
    }

    @Test
    void scenario12_deleteFriendTwiceAndKeepReferralHistory() {
        ApiResponse registered = post("/api/users/register", null,
                obj("login", "user6", "referralCode", "DEMO0001"));
        assertEquals(200, registered.status());
        long user6Id = registered.body().get("id").asLong();

        long requestId = makeFriends(user6Id, 1);
        assertEquals(1, get("/api/me/friends", user6Id).body().get("friends").size());
        assertEquals(1, get("/api/me/friends", 1).body().get("friends").size());

        ApiResponse firstDelete = delete("/api/me/friends/1", user6Id);
        assertEquals(204, firstDelete.status());
        assertNull(firstDelete.body());

        ApiResponse secondDelete = delete("/api/me/friends/1", user6Id);
        assertEquals(204, secondDelete.status());

        assertTrue(get("/api/me/friends", user6Id).body().get("friends").isEmpty());
        assertTrue(get("/api/me/friends", 1).body().get("friends").isEmpty());

        ApiResponse invited = get("/api/me/invited", 1);
        assertEquals(1, invited.body().get("count").asInt());
        assertEquals(user6Id, invited.body().get("invited").get(0).get("id").asLong());
        assertEquals("user6", invited.body().get("invited").get(0).get("login").asText());

        ApiResponse acceptAgain = post("/api/friend-requests/" + requestId + "/accept", 1, null);
        assertEquals(200, acceptAgain.status());
        assertEquals("accepted", acceptAgain.body().get("status").asText());
        assertTrue(get("/api/me/friends", user6Id).body().get("friends").isEmpty());
        assertTrue(get("/api/me/friends", 1).body().get("friends").isEmpty());
    }

    @Test
    void eitherParticipantCanDeleteFriendship() {
        makeFriends(2, 3);
        assertEquals(204, delete("/api/me/friends/2", 3).status());
        assertTrue(get("/api/me/friends", 2).body().get("friends").isEmpty());
        assertTrue(get("/api/me/friends", 3).body().get("friends").isEmpty());
    }

    @Test
    void deletingNonFriendIsIdempotentButMissingUserIsNotFound() {
        assertEquals(204, delete("/api/me/friends/3", 2).status());
        assertEquals(404, delete("/api/me/friends/999", 2).status());
        assertEquals(400, delete("/api/me/friends/2", 2).status());
        assertEquals(401, delete("/api/me/friends/3", null).status());
    }

    @Test
    void afterUnfriendNewRequestCanBeSentAndAccepted() {
        makeFriends(2, 3);
        delete("/api/me/friends/3", 2);

        ApiResponse newRequest = post("/api/friend-requests", 2, obj("receiverId", 3));
        assertEquals(200, newRequest.status());
        long id = newRequest.body().get("id").asLong();
        assertEquals(200, post("/api/friend-requests/" + id + "/accept", 3, null).status());
        assertEquals(1, get("/api/me/friends", 2).body().get("friends").size());
        assertEquals(1, get("/api/me/friends", 3).body().get("friends").size());
    }

    @Test
    void incomingAndOutgoingOnlyContainOwnRequests() {
        post("/api/friend-requests", 2, obj("receiverId", 3));
        assertEquals(1, get("/api/friend-requests/incoming", 3).body().get("requests").size());
        assertTrue(get("/api/friend-requests/incoming", 4).body().get("requests").isEmpty());
        assertEquals(1, get("/api/friend-requests/outgoing", 2).body().get("requests").size());
        assertTrue(get("/api/friend-requests/outgoing", 4).body().get("requests").isEmpty());
        assertNotEquals("", get("/api/me/friends", 2).raw());
    }
}
