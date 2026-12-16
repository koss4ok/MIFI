package ru.mifi.referral;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PersistenceTest extends ApiTestSupport {

    @Test
    void scenario13_repeatedOperationsAndDataSurviveRestart() {
        // Повторная отправка открытой заявки возвращает тот же ID.
        ApiResponse first = post("/api/friend-requests", 2, obj("receiverId", 3));
        ApiResponse duplicate = post("/api/friend-requests", 2, obj("receiverId", 3));
        assertEquals(200, first.status());
        assertEquals(200, duplicate.status());
        long requestId = first.body().get("id").asLong();
        assertEquals(requestId, duplicate.body().get("id").asLong());

        // Принятие и повторное принятие не создают вторую дружбу.
        assertEquals(200, post("/api/friend-requests/" + requestId + "/accept", 3, null).status());
        assertEquals(200, post("/api/friend-requests/" + requestId + "/accept", 3, null).status());
        assertEquals(1, get("/api/me/friends", 2).body().get("friends").size());
        assertEquals(1, get("/api/me/friends", 3).body().get("friends").size());

        // Регистрация по приглашению и открытая заявка для проверки после перезапуска.
        ApiResponse registered = post("/api/users/register", null,
                obj("login", "user6", "referralCode", "DEMO0001"));
        assertEquals(200, registered.status());
        String user6Code = registered.body().get("referralCode").asText();
        long openRequestId = post("/api/friend-requests", 4, obj("receiverId", 5))
                .body().get("id").asLong();

        restartApp();

        ApiResponse codeAfterRestart = get("/api/me/referral-code", 1);
        assertEquals(200, codeAfterRestart.status());
        assertEquals("DEMO0001", codeAfterRestart.body().get("referralCode").asText());

        ApiResponse invited = get("/api/me/invited", 1);
        assertEquals(1, invited.body().get("count").asInt());
        assertEquals("user6", invited.body().get("invited").get(0).get("login").asText());
        assertEquals(user6Code, get("/api/me/referral-code", 6).body().get("referralCode").asText());

        ApiResponse incomingForThree = get("/api/friend-requests/incoming", 3);
        assertTrue(incomingForThree.body().get("requests").isEmpty());
        ApiResponse incomingForFive = get("/api/friend-requests/incoming", 5);
        assertEquals(1, incomingForFive.body().get("requests").size());
        assertEquals(openRequestId, incomingForFive.body().get("requests").get(0).get("id").asLong());
        assertEquals(4, incomingForFive.body().get("requests").get(0).get("senderId").asLong());

        JsonNode friendRequests = get("/api/friend-requests/outgoing", 2).body().get("requests");
        assertEquals(1, friendRequests.size());
        assertEquals("accepted", friendRequests.get(0).get("status").asText());

        assertEquals(1, get("/api/me/friends", 2).body().get("friends").size());
        assertEquals(3, get("/api/me/friends", 2).body().get("friends").get(0).get("id").asLong());
        assertEquals(1, get("/api/me/friends", 3).body().get("friends").size());
        assertEquals(2, get("/api/me/friends", 3).body().get("friends").get(0).get("id").asLong());

        // После перезапуска можно продолжать работу с базой.
        ApiResponse newUser = post("/api/users/register", null, obj("login", "user7"));
        assertEquals(200, newUser.status());
        assertEquals(7, newUser.body().get("id").asLong());
    }

    @Test
    void closedAndCancelledRequestsSurviveRestart() {
        long rejectedId = post("/api/friend-requests", 2, obj("receiverId", 3)).body().get("id").asLong();
        post("/api/friend-requests/" + rejectedId + "/reject", 3, null);
        long cancelledId = post("/api/friend-requests", 2, obj("receiverId", 4)).body().get("id").asLong();
        post("/api/friend-requests/" + cancelledId + "/cancel", 2, null);

        restartApp();

        JsonNode requests = get("/api/friend-requests/outgoing", 2).body().get("requests");
        assertEquals(2, requests.size());
        assertEquals("rejected", requests.get(0).get("status").asText());
        assertEquals("cancelled", requests.get(1).get("status").asText());
        assertTrue(get("/api/me/friends", 2).body().get("friends").isEmpty());
    }
}
