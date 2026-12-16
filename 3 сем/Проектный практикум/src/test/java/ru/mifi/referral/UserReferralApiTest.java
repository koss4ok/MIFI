package ru.mifi.referral;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UserReferralApiTest extends ApiTestSupport {

    @Test
    void scenario1_getReferralCodeIsStable() {
        ApiResponse first = get("/api/me/referral-code", 1);
        ApiResponse second = get("/api/me/referral-code", 1);

        assertEquals(200, first.status());
        assertEquals(1, first.body().get("userId").asLong());
        assertEquals("DEMO0001", first.body().get("referralCode").asText());
        assertEquals(second.status(), 200);
        assertEquals(first.body(), second.body());
    }

    @Test
    void scenario2_registerByValidCodeCreatesUserAndReferralLink() {
        ApiResponse registration = post("/api/users/register", null,
                obj("login", "user6", "referralCode", "DEMO0001"));

        assertEquals(200, registration.status());
        assertEquals(6, registration.body().get("id").asLong());
        assertEquals("user6", registration.body().get("login").asText());
        assertEquals(1, registration.body().get("referrerId").asLong());
        String code = registration.body().get("referralCode").asText();
        assertTrue(code.matches("[A-Z0-9]{8}"), "Код должен состоять из 8 заглавных букв и цифр");

        ApiResponse invited = get("/api/me/invited", 1);
        assertEquals(200, invited.status());
        assertEquals(1, invited.body().get("count").asInt());
        assertEquals(1, invited.body().get("invited").size());
        assertEquals(6, invited.body().get("invited").get(0).get("id").asLong());
        assertEquals("user6", invited.body().get("invited").get(0).get("login").asText());

        assertEquals(0, get("/api/me/friends", 1).body().get("friends").size());
        assertEquals(0, get("/api/me/friends", 6).body().get("friends").size());

        ApiResponse codeResponse = get("/api/me/referral-code", 6);
        assertEquals(200, codeResponse.status());
        assertEquals(code, codeResponse.body().get("referralCode").asText());
    }

    @Test
    void scenario3_unknownReferralCodeDoesNotCreateUser() {
        ApiResponse failed = post("/api/users/register", null,
                obj("login", "user6", "referralCode", "ZZZZ9999"));

        assertEquals(400, failed.status());
        assertEquals("UNKNOWN_REFERRAL_CODE", failed.body().get("code").asText());
        assertEquals(0, get("/api/me/invited", 1).body().get("count").asInt());

        ApiResponse retry = post("/api/users/register", null, obj("login", "user6"));
        assertEquals(200, retry.status());
        assertEquals(6, retry.body().get("id").asLong());
        assertEquals(0, get("/api/me/invited", 1).body().get("count").asInt());
    }

    @Test
    void scenario10_registerWithoutCodeAndDuplicateLogin() {
        ApiResponse created = post("/api/users/register", null, obj("login", "soloUser"));

        assertEquals(200, created.status());
        assertEquals(6, created.body().get("id").asLong());
        String code = created.body().get("referralCode").asText();
        assertTrue(code.matches("[A-Z0-9]{8}"));
        assertTrue(created.body().has("referrerId"));
        assertTrue(created.body().get("referrerId").isNull());

        ApiResponse duplicate = post("/api/users/register", null, obj("login", "soloUser"));
        assertEquals(409, duplicate.status());
        assertEquals("LOGIN_ALREADY_EXISTS", duplicate.body().get("code").asText());

        ApiResponse existingWithOwnCode = post("/api/users/register", null,
                obj("login", "user1", "referralCode", "DEMO0001"));
        assertEquals(409, existingWithOwnCode.status());
        assertEquals("LOGIN_ALREADY_EXISTS", existingWithOwnCode.body().get("code").asText());
        assertEquals(0, get("/api/me/invited", 1).body().get("count").asInt());
    }

    @Test
    void scenario11_invitedListIsPersonalAndHasCount() {
        post("/api/users/register", null, obj("login", "user6", "referralCode", "DEMO0001"));

        ApiResponse invitedByOne = get("/api/me/invited", 1);
        assertEquals(200, invitedByOne.status());
        assertEquals(1, invitedByOne.body().get("count").asInt());
        assertEquals(1, invitedByOne.body().get("invited").size());
        assertEquals("user6", invitedByOne.body().get("invited").get(0).get("login").asText());

        ApiResponse invitedByTwo = get("/api/me/invited", 2);
        assertEquals(200, invitedByTwo.status());
        assertEquals(0, invitedByTwo.body().get("count").asInt());
        assertTrue(invitedByTwo.body().get("invited").isEmpty());
    }

    @Test
    void registerWithReferralLinkQueryParameterWorksTheSameWay() {
        ApiResponse response = post("/api/users/register?ref=DEMO0002", null, obj("login", "linkUser"));

        assertEquals(200, response.status());
        assertEquals(2, response.body().get("referrerId").asLong());
        ApiResponse invited = get("/api/me/invited", 2);
        assertEquals(1, invited.body().get("count").asInt());
        assertEquals("linkUser", invited.body().get("invited").get(0).get("login").asText());
    }

    @Test
    void differentCodesInBodyAndQueryAreRejected() {
        ApiResponse response = post("/api/users/register?ref=DEMO0002", null,
                obj("login", "user6", "referralCode", "DEMO0001"));

        assertEquals(400, response.status());
        assertEquals("BAD_REQUEST", response.body().get("code").asText());
        assertEquals(0, get("/api/me/invited", 1).body().get("count").asInt());
        assertEquals(0, get("/api/me/invited", 2).body().get("count").asInt());
    }

    @Test
    void invalidRegistrationRequestsReturnBadRequest() {
        assertEquals(400, post("/api/users/register", null, obj("login", "   ")).status());
        assertEquals(400, post("/api/users/register", null, "{}").status());
        assertEquals(400, post("/api/users/register", null, "{not-json").status());
        assertEquals(400, post("/api/users/register", null, obj("login", 123)).status());
        assertEquals(400, post("/api/users/register", null,
                obj("login", "user6", "referralCode", 123)).status());
    }

    @Test
    void generatedCodesAreUniqueAndValid() {
        String[] logins = {"u6", "u7", "u8", "u9", "u10", "u11"};
        String[] codes = new String[logins.length];
        for (int i = 0; i < logins.length; i++) {
            ApiResponse response = post("/api/users/register", null, obj("login", logins[i]));
            assertEquals(200, response.status());
            codes[i] = response.body().get("referralCode").asText();
            assertTrue(codes[i].matches("[A-Z0-9]{8}"));
        }
        for (int i = 0; i < codes.length; i++) {
            for (int j = i + 1; j < codes.length; j++) {
                assertNotEquals(codes[i], codes[j]);
            }
        }
    }

    @Test
    void protectedReferralOperationsRequireKnownUserHeader() {
        ApiResponse missing = get("/api/me/referral-code", null);
        assertEquals(401, missing.status());
        assertEquals("UNAUTHORIZED", missing.body().get("code").asText());

        assertEquals(401, get("/api/me/referral-code", "abc").status());
        assertEquals(401, get("/api/me/referral-code", 999).status());
        assertEquals(401, get("/api/me/invited", 999).status());
    }

    @Test
    void healthAndUnknownRoutes() {
        ApiResponse health = get("/health", null);
        assertEquals(200, health.status());
        assertEquals("ok", health.body().get("status").asText());

        ApiResponse unknown = get("/api/does-not-exist", null);
        assertEquals(404, unknown.status());
        assertEquals("NOT_FOUND", unknown.body().get("code").asText());

        ApiResponse wrongMethod = get("/api/users/register", null);
        assertEquals(405, wrongMethod.status());
        assertEquals("METHOD_NOT_ALLOWED", wrongMethod.body().get("code").asText());
    }

    @Test
    void errorResponseHasUnifiedFormat() {
        JsonNode error = post("/api/users/register", null, "{}").body();
        assertEquals(400, error.get("status").asInt());
        assertTrue(error.has("code"));
        assertTrue(error.has("message"));
        assertTrue(error.get("message").isTextual());
    }
}
