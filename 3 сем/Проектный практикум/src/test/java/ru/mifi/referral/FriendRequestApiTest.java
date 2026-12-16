package ru.mifi.referral;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FriendRequestApiTest extends ApiTestSupport {

    private long sendRequest(long senderId, long receiverId) {
        ApiResponse response = post("/api/friend-requests", senderId, obj("receiverId", receiverId));
        assertEquals(200, response.status());
        assertEquals("pending", response.body().get("status").asText());
        return response.body().get("id").asLong();
    }

    @Test
    void scenario4_sendFriendRequestCreatesPendingRequest() {
        ApiResponse response = post("/api/friend-requests", 2, obj("receiverId", 3));

        assertEquals(200, response.status());
        assertEquals("pending", response.body().get("status").asText());
        assertEquals(2, response.body().get("senderId").asLong());
        assertEquals(3, response.body().get("receiverId").asLong());
        assertTrue(response.body().get("id").asLong() > 0);
        assertEquals(0, get("/api/me/friends", 2).body().get("friends").size());
        assertEquals(0, get("/api/me/friends", 3).body().get("friends").size());
    }

    @Test
    void scenario5_incomingRequestsVisibleOnlyToReceiver() {
        long id = sendRequest(2, 3);

        ApiResponse incoming = get("/api/friend-requests/incoming", 3);
        assertEquals(200, incoming.status());
        assertEquals(1, incoming.body().get("requests").size());
        JsonNode request = incoming.body().get("requests").get(0);
        assertEquals(id, request.get("id").asLong());
        assertEquals(2, request.get("senderId").asLong());
        assertEquals("pending", request.get("status").asText());

        assertTrue(get("/api/friend-requests/incoming", 2).body().get("requests").isEmpty());
        assertTrue(get("/api/friend-requests/incoming", 4).body().get("requests").isEmpty());
    }

    @Test
    void scenario6_acceptCreatesBidirectionalFriendshipAndIsIdempotent() {
        long id = sendRequest(2, 3);

        ApiResponse accepted = post("/api/friend-requests/" + id + "/accept", 3, null);
        assertEquals(200, accepted.status());
        assertEquals(id, accepted.body().get("id").asLong());
        assertEquals("accepted", accepted.body().get("status").asText());

        ApiResponse friendsOfTwo = get("/api/me/friends", 2);
        ApiResponse friendsOfThree = get("/api/me/friends", 3);
        assertEquals(1, friendsOfTwo.body().get("friends").size());
        assertEquals(3, friendsOfTwo.body().get("friends").get(0).get("id").asLong());
        assertEquals("user3", friendsOfTwo.body().get("friends").get(0).get("login").asText());
        assertEquals(1, friendsOfThree.body().get("friends").size());
        assertEquals(2, friendsOfThree.body().get("friends").get(0).get("id").asLong());
        assertEquals("user2", friendsOfThree.body().get("friends").get(0).get("login").asText());

        ApiResponse repeat = post("/api/friend-requests/" + id + "/accept", 3, null);
        assertEquals(200, repeat.status());
        assertEquals("accepted", repeat.body().get("status").asText());
        assertEquals(1, get("/api/me/friends", 2).body().get("friends").size());
        assertEquals(1, get("/api/me/friends", 3).body().get("friends").size());
        assertTrue(get("/api/friend-requests/incoming", 3).body().get("requests").isEmpty());
    }

    @Test
    void scenario7_rejectDoesNotCreateFriendshipAndAllowsNewRequest() {
        long firstId = sendRequest(2, 3);

        ApiResponse rejected = post("/api/friend-requests/" + firstId + "/reject", 3, null);
        assertEquals(200, rejected.status());
        assertEquals("rejected", rejected.body().get("status").asText());

        assertEquals(0, get("/api/me/friends", 2).body().get("friends").size());
        assertEquals(0, get("/api/me/friends", 3).body().get("friends").size());
        assertTrue(get("/api/friend-requests/incoming", 3).body().get("requests").isEmpty());

        ApiResponse repeatReject = post("/api/friend-requests/" + firstId + "/reject", 3, null);
        assertEquals(200, repeatReject.status());
        assertEquals("rejected", repeatReject.body().get("status").asText());

        long secondId = sendRequest(2, 3);
        assertNotEquals(firstId, secondId);
        assertEquals(1, get("/api/friend-requests/incoming", 3).body().get("requests").size());
    }

    @Test
    void scenario8_forbiddenActionAndReverseRequestConflict() {
        long id = sendRequest(2, 3);

        ApiResponse foreignAccept = post("/api/friend-requests/" + id + "/accept", 4, null);
        assertEquals(403, foreignAccept.status());
        assertEquals("FORBIDDEN", foreignAccept.body().get("code").asText());

        ApiResponse senderAccept = post("/api/friend-requests/" + id + "/accept", 2, null);
        assertEquals(403, senderAccept.status());

        ApiResponse foreignReject = post("/api/friend-requests/" + id + "/reject", 4, null);
        assertEquals(403, foreignReject.status());

        ApiResponse missingHeader = post("/api/friend-requests/" + id + "/accept", null, null);
        assertEquals(401, missingHeader.status());
        assertEquals(401, post("/api/friend-requests/" + id + "/accept", 999, null).status());

        ApiResponse reverse = post("/api/friend-requests", 3, obj("receiverId", 2));
        assertEquals(409, reverse.status());
        assertEquals("REVERSE_REQUEST_EXISTS", reverse.body().get("code").asText());

        assertEquals("pending", get("/api/friend-requests/incoming", 3)
                .body().get("requests").get(0).get("status").asText());
    }

    @Test
    void scenario9_friendsListIsStable() {
        long id = sendRequest(2, 3);
        post("/api/friend-requests/" + id + "/accept", 3, null);

        ApiResponse first = get("/api/me/friends", 2);
        ApiResponse second = get("/api/me/friends", 2);
        assertEquals(200, first.status());
        assertEquals(first.body(), second.body());
        assertEquals(3, first.body().get("friends").get(0).get("id").asLong());
        assertEquals("user3", first.body().get("friends").get(0).get("login").asText());
        assertEquals(1, first.body().get("friends").size());
    }

    @Test
    void duplicateOpenRequestReturnsSameId() {
        ApiResponse first = post("/api/friend-requests", 2, obj("receiverId", 3));
        ApiResponse second = post("/api/friend-requests", 2, obj("receiverId", 3));

        assertEquals(200, second.status());
        assertEquals(first.body().get("id").asLong(), second.body().get("id").asLong());
        assertEquals("pending", second.body().get("status").asText());
        assertEquals(1, get("/api/friend-requests/incoming", 3).body().get("requests").size());
    }

    @Test
    void alreadyFriendsCannotSendNewRequest() {
        long id = sendRequest(2, 3);
        post("/api/friend-requests/" + id + "/accept", 3, null);

        ApiResponse response = post("/api/friend-requests", 2, obj("receiverId", 3));
        assertEquals(409, response.status());
        assertEquals("ALREADY_FRIENDS", response.body().get("code").asText());
        assertEquals(409, post("/api/friend-requests", 3, obj("receiverId", 2)).status());
    }

    @Test
    void sendRequestValidationAndErrors() {
        ApiResponse self = post("/api/friend-requests", 2, obj("receiverId", 2));
        assertEquals(400, self.status());
        assertEquals("SELF_REQUEST", self.body().get("code").asText());

        ApiResponse missingReceiver = post("/api/friend-requests", 2, obj("receiverId", 999));
        assertEquals(404, missingReceiver.status());
        assertEquals("USER_NOT_FOUND", missingReceiver.body().get("code").asText());

        assertEquals(400, post("/api/friend-requests", 2, "{}").status());
        assertEquals(400, post("/api/friend-requests", 2, obj("receiverId", "3")).status());
        assertEquals(400, post("/api/friend-requests", 2, obj("receiverId", 0)).status());
        assertEquals(401, post("/api/friend-requests", null, obj("receiverId", 3)).status());
        assertEquals(404, post("/api/friend-requests/9999/accept", 3, null).status());
    }

    @Test
    void acceptedRequestCannotBeRejectedAndRejectedCannotBeAccepted() {
        long acceptedId = sendRequest(2, 3);
        post("/api/friend-requests/" + acceptedId + "/accept", 3, null);
        ApiResponse rejectAccepted = post("/api/friend-requests/" + acceptedId + "/reject", 3, null);
        assertEquals(409, rejectAccepted.status());
        assertEquals("INVALID_REQUEST_STATE", rejectAccepted.body().get("code").asText());

        long rejectedId = sendRequest(2, 4);
        post("/api/friend-requests/" + rejectedId + "/reject", 4, null);
        ApiResponse acceptRejected = post("/api/friend-requests/" + rejectedId + "/accept", 4, null);
        assertEquals(409, acceptRejected.status());
    }

    @Test
    void outgoingRequestsShowReceiverAndStatus() {
        long acceptedId = sendRequest(2, 3);
        post("/api/friend-requests/" + acceptedId + "/accept", 3, null);
        long rejectedId = sendRequest(2, 4);
        post("/api/friend-requests/" + rejectedId + "/reject", 4, null);
        long pendingId = sendRequest(2, 5);

        ApiResponse outgoing = get("/api/friend-requests/outgoing", 2);
        assertEquals(200, outgoing.status());
        assertEquals(3, outgoing.body().get("requests").size());

        JsonNode first = outgoing.body().get("requests").get(0);
        assertEquals(acceptedId, first.get("id").asLong());
        assertEquals(3, first.get("receiverId").asLong());
        assertEquals("accepted", first.get("status").asText());

        JsonNode second = outgoing.body().get("requests").get(1);
        assertEquals(rejectedId, second.get("id").asLong());
        assertEquals(4, second.get("receiverId").asLong());
        assertEquals("rejected", second.get("status").asText());

        JsonNode third = outgoing.body().get("requests").get(2);
        assertEquals(pendingId, third.get("id").asLong());
        assertEquals(5, third.get("receiverId").asLong());
        assertEquals("pending", third.get("status").asText());

        assertTrue(get("/api/friend-requests/outgoing", 3).body().get("requests").isEmpty());
    }

    @Test
    void cancelRequestAllowsNewRequestAndChecksSender() {
        long id = sendRequest(2, 3);

        ApiResponse forbidden = post("/api/friend-requests/" + id + "/cancel", 3, null);
        assertEquals(403, forbidden.status());
        assertEquals(403, post("/api/friend-requests/" + id + "/cancel", 4, null).status());

        ApiResponse cancelled = post("/api/friend-requests/" + id + "/cancel", 2, null);
        assertEquals(200, cancelled.status());
        assertEquals("cancelled", cancelled.body().get("status").asText());
        assertTrue(get("/api/friend-requests/incoming", 3).body().get("requests").isEmpty());

        ApiResponse repeat = post("/api/friend-requests/" + id + "/cancel", 2, null);
        assertEquals(200, repeat.status());
        assertEquals("cancelled", repeat.body().get("status").asText());

        ApiResponse acceptCancelled = post("/api/friend-requests/" + id + "/accept", 3, null);
        assertEquals(409, acceptCancelled.status());

        ApiResponse newRequest = post("/api/friend-requests", 2, obj("receiverId", 3));
        assertEquals(200, newRequest.status());
        assertNotEquals(id, newRequest.body().get("id").asLong());
        assertEquals("pending", newRequest.body().get("status").asText());

        long acceptedId = newRequest.body().get("id").asLong();
        post("/api/friend-requests/" + acceptedId + "/accept", 3, null);
        ApiResponse cancelAccepted = post("/api/friend-requests/" + acceptedId + "/cancel", 2, null);
        assertEquals(409, cancelAccepted.status());
    }
}
