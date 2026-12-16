package ru.mifi.referral;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConcurrencyTest extends ApiTestSupport {

    private List<ApiResponse> concurrently(Callable<ApiResponse> first, Callable<ApiResponse> second)
            throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<ApiResponse> wrappedFirst = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return first.call();
            };
            Callable<ApiResponse> wrappedSecond = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return second.call();
            };
            Future<ApiResponse> firstFuture = executor.submit(wrappedFirst);
            Future<ApiResponse> secondFuture = executor.submit(wrappedSecond);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            return List.of(
                    firstFuture.get(10, TimeUnit.SECONDS),
                    secondFuture.get(10, TimeUnit.SECONDS)
            );
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void simultaneousCrossRequestsCreateOnlyOnePendingRequest() throws Exception {
        List<ApiResponse> responses = concurrently(
                () -> post("/api/friend-requests", 2, obj("receiverId", 3)),
                () -> post("/api/friend-requests", 3, obj("receiverId", 2))
        );

        List<Integer> statuses = responses.stream().map(ApiResponse::status).sorted().toList();
        assertEquals(List.of(200, 409), statuses);

        int pendingFromTwo = countPending(get("/api/friend-requests/outgoing", 2).body());
        int pendingFromThree = countPending(get("/api/friend-requests/outgoing", 3).body());
        assertEquals(1, pendingFromTwo + pendingFromThree);

        int incomingTwo = get("/api/friend-requests/incoming", 2).body().get("requests").size();
        int incomingThree = get("/api/friend-requests/incoming", 3).body().get("requests").size();
        assertEquals(1, incomingTwo + incomingThree);
    }

    @Test
    void simultaneousDuplicateRequestsReturnSameRequestId() throws Exception {
        List<ApiResponse> responses = concurrently(
                () -> post("/api/friend-requests", 2, obj("receiverId", 3)),
                () -> post("/api/friend-requests", 2, obj("receiverId", 3))
        );

        assertEquals(200, responses.get(0).status());
        assertEquals(200, responses.get(1).status());
        assertEquals(responses.get(0).body().get("id").asLong(), responses.get(1).body().get("id").asLong());
        assertEquals(1, get("/api/friend-requests/incoming", 3).body().get("requests").size());
        assertEquals(1, countPending(get("/api/friend-requests/outgoing", 2).body()));
    }

    @Test
    void simultaneousAcceptDoesNotDuplicateFriendship() throws Exception {
        long requestId = post("/api/friend-requests", 2, obj("receiverId", 3)).body().get("id").asLong();

        List<ApiResponse> responses = concurrently(
                () -> post("/api/friend-requests/" + requestId + "/accept", 3, null),
                () -> post("/api/friend-requests/" + requestId + "/accept", 3, null)
        );

        assertEquals(200, responses.get(0).status());
        assertEquals(200, responses.get(1).status());
        assertEquals("accepted", responses.get(0).body().get("status").asText());
        assertEquals("accepted", responses.get(1).body().get("status").asText());
        assertEquals(1, get("/api/me/friends", 2).body().get("friends").size());
        assertEquals(1, get("/api/me/friends", 3).body().get("friends").size());
    }

    @Test
    void simultaneousRegistrationWithSameLoginCreatesOnlyOneUser() throws Exception {
        List<ApiResponse> responses = concurrently(
                () -> post("/api/users/register", null, obj("login", "raceUser", "referralCode", "DEMO0001")),
                () -> post("/api/users/register", null, obj("login", "raceUser", "referralCode", "DEMO0001"))
        );

        List<Integer> statuses = new ArrayList<>(responses.stream().map(ApiResponse::status).sorted().toList());
        assertEquals(List.of(200, 409), statuses);
        ApiResponse invited = get("/api/me/invited", 1);
        assertEquals(1, invited.body().get("count").asInt());
        long winnerId = responses.stream()
                .filter(response -> response.status() == 200)
                .findFirst()
                .orElseThrow()
                .body().get("id").asLong();
        assertEquals(6, winnerId);
    }

    @Test
    void simultaneousAcceptAndRejectLeavesSingleConsistentState() throws Exception {
        long requestId = post("/api/friend-requests", 2, obj("receiverId", 3)).body().get("id").asLong();

        List<ApiResponse> responses = concurrently(
                () -> post("/api/friend-requests/" + requestId + "/accept", 3, null),
                () -> post("/api/friend-requests/" + requestId + "/reject", 3, null)
        );

        List<Integer> statuses = responses.stream().map(ApiResponse::status).sorted().toList();
        assertEquals(List.of(200, 409), statuses);

        JsonNode outgoing = get("/api/friend-requests/outgoing", 2).body().get("requests");
        String status = outgoing.get(0).get("status").asText();
        int friends = get("/api/me/friends", 2).body().get("friends").size();
        if (status.equals("accepted")) {
            assertEquals(1, friends);
        } else {
            assertEquals("rejected", status);
            assertEquals(0, friends);
        }
    }

    private int countPending(JsonNode body) {
        int count = 0;
        for (JsonNode request : body.get("requests")) {
            if ("pending".equals(request.get("status").asText())) {
                count++;
            }
        }
        return count;
    }
}
