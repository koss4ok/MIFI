package ru.mifi.referral;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;

abstract class ApiTestSupport {

    @TempDir
    protected Path tempDir;

    protected Path dbPath;
    protected ReferralApplication app;
    protected HttpClient httpClient;
    protected String baseUrl;
    protected final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void startDefaultApp() {
        dbPath = tempDir.resolve("test.db");
        startApp(true);
    }

    @AfterEach
    void stopDefaultApp() {
        if (app != null) {
            app.close();
            app = null;
        }
    }

    protected void startApp(boolean seedDemo) {
        app = new ReferralApplication(dbPath.toString());
        if (seedDemo) {
            app.seedDemoData();
        }
        app.start(0);
        httpClient = HttpClient.newHttpClient();
        baseUrl = "http://127.0.0.1:" + app.port();
    }

    protected void restartApp() {
        app.close();
        app = null;
        startApp(false);
    }

    protected ApiResponse get(String path, Object userId) {
        return request("GET", path, userId, null);
    }

    protected ApiResponse post(String path, Object userId, String body) {
        return request("POST", path, userId, body);
    }

    protected ApiResponse delete(String path, Object userId) {
        return request("DELETE", path, userId, null);
    }

    protected ApiResponse request(String method, String path, Object userId, String body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path));
            if (userId != null) {
                builder.header("X-User-Id", String.valueOf(userId));
            }
            if (body != null) {
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(body));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode json = null;
            if (response.body() != null && !response.body().isBlank()) {
                json = mapper.readTree(response.body());
            }
            return new ApiResponse(response.statusCode(), json, response.body());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    protected String obj(Object... keyValues) {
        ObjectNode node = mapper.createObjectNode();
        for (int i = 0; i < keyValues.length; i += 2) {
            String key = (String) keyValues[i];
            Object value = keyValues[i + 1];
            if (value == null) {
                node.putNull(key);
            } else if (value instanceof Number number) {
                node.put(key, number.longValue());
            } else {
                node.put(key, value.toString());
            }
        }
        return node.toString();
    }

    protected record ApiResponse(int status, JsonNode body, String raw) {
    }
}
