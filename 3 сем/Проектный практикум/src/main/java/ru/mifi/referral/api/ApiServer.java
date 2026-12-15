package ru.mifi.referral.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mifi.referral.model.FriendRequest;
import ru.mifi.referral.model.FriendRequestStatus;
import ru.mifi.referral.model.User;
import ru.mifi.referral.model.UserSummary;
import ru.mifi.referral.service.FriendService;
import ru.mifi.referral.service.ReferralCodeResult;
import ru.mifi.referral.service.RegistrationResult;
import ru.mifi.referral.service.UserService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ApiServer {

    private static final Logger log = LoggerFactory.getLogger(ApiServer.class);
    private static final Pattern FRIEND_REQUEST_ACTION =
            Pattern.compile("^/api/friend-requests/(\\d+)/(accept|reject|cancel)$");
    private static final Pattern FRIEND_DELETE =
            Pattern.compile("^/api/me/friends/(\\d+)$");

    private final UserService userService;
    private final FriendService friendService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicBoolean started = new AtomicBoolean(false);

    private HttpServer server;
    private ExecutorService executor;

    public ApiServer(UserService userService, FriendService friendService) {
        this.userService = userService;
        this.friendService = friendService;
    }

    public void start(int port) {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException("Сервер уже запущен");
        }
        try {
            server = HttpServer.create(new InetSocketAddress(port), 0);
            executor = Executors.newFixedThreadPool(16, runnable -> {
                Thread thread = new Thread(runnable);
                thread.setName("api-worker");
                return thread;
            });
            server.setExecutor(executor);
            server.createContext("/", this::handle);
            server.start();
        } catch (IOException e) {
            started.set(false);
            throw new IllegalStateException("Не удалось запустить HTTP-сервер", e);
        }
    }

    public int port() {
        if (server == null) {
            throw new IllegalStateException("Сервер ещё не запущен");
        }
        return server.getAddress().getPort();
    }

    public void stop() {
        if (started.compareAndSet(true, false)) {
            if (server != null) {
                server.stop(0);
            }
            if (executor != null) {
                executor.shutdownNow();
            }
        }
    }

    private void handle(HttpExchange exchange) {
        try {
            String path = normalizePath(exchange.getRequestURI().getPath());
            String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);

            if (path.equals("/health")) {
                requireMethod(method, "GET");
                sendJson(exchange, 200, fields("status", "ok"));
                return;
            }

            if (path.equals("/api/users/register")) {
                requireMethod(method, "POST");
                handleRegister(exchange);
                return;
            }

            if (path.equals("/api/me/referral-code")) {
                requireMethod(method, "GET");
                User current = requireCurrentUser(exchange);
                ReferralCodeResult result = userService.getReferralCode(current.id());
                sendJson(exchange, 200, fields(
                        "userId", result.userId(),
                        "referralCode", result.referralCode()
                ));
                return;
            }

            if (path.equals("/api/me/invited")) {
                requireMethod(method, "GET");
                User current = requireCurrentUser(exchange);
                List<UserSummary> invited = userService.getInvitedUsers(current.id());
                List<Map<String, Object>> payload = new ArrayList<>();
                for (UserSummary user : invited) {
                    payload.add(fields("id", user.id(), "login", user.login()));
                }
                sendJson(exchange, 200, fields("invited", payload, "count", payload.size()));
                return;
            }

            if (path.equals("/api/friend-requests")) {
                requireMethod(method, "POST");
                User current = requireCurrentUser(exchange);
                JsonNode body = readJsonBody(exchange);
                JsonNode receiverNode = body.get("receiverId");
                if (receiverNode == null || !receiverNode.isIntegralNumber()
                        || !receiverNode.canConvertToLong() || receiverNode.asLong() <= 0) {
                    throw new ApiException(400, "BAD_REQUEST",
                            "Поле receiverId обязательно и должно быть положительным целым числом");
                }
                FriendRequest request = friendService.sendRequest(current.id(), receiverNode.asLong());
                sendJson(exchange, 200, friendRequestPayload(request));
                return;
            }

            if (path.equals("/api/friend-requests/incoming")) {
                requireMethod(method, "GET");
                User current = requireCurrentUser(exchange);
                List<Map<String, Object>> requests = new ArrayList<>();
                for (FriendRequest request : friendService.getIncomingPending(current.id())) {
                    requests.add(fields(
                            "id", request.id(),
                            "senderId", request.senderId(),
                            "status", request.status().value()
                    ));
                }
                sendJson(exchange, 200, fields("requests", requests));
                return;
            }

            if (path.equals("/api/friend-requests/outgoing")) {
                requireMethod(method, "GET");
                User current = requireCurrentUser(exchange);
                List<Map<String, Object>> requests = new ArrayList<>();
                for (FriendRequest request : friendService.getOutgoing(current.id())) {
                    requests.add(fields(
                            "id", request.id(),
                            "receiverId", request.receiverId(),
                            "status", request.status().value()
                    ));
                }
                sendJson(exchange, 200, fields("requests", requests));
                return;
            }

            Matcher actionMatcher = FRIEND_REQUEST_ACTION.matcher(path);
            if (actionMatcher.matches()) {
                requireMethod(method, "POST");
                User current = requireCurrentUser(exchange);
                long requestId = parseId(actionMatcher.group(1), "ID заявки");
                String action = actionMatcher.group(2);
                FriendRequest request = switch (action) {
                    case "accept" -> friendService.accept(current.id(), requestId);
                    case "reject" -> friendService.reject(current.id(), requestId);
                    case "cancel" -> friendService.cancel(current.id(), requestId);
                    default -> throw new ApiException(404, "NOT_FOUND", "Неизвестное действие: " + action);
                };
                sendJson(exchange, 200, friendRequestPayload(request));
                return;
            }

            if (path.equals("/api/me/friends")) {
                requireMethod(method, "GET");
                User current = requireCurrentUser(exchange);
                List<Map<String, Object>> friends = new ArrayList<>();
                for (UserSummary friend : friendService.getFriends(current.id())) {
                    friends.add(fields("id", friend.id(), "login", friend.login()));
                }
                sendJson(exchange, 200, fields("friends", friends));
                return;
            }

            Matcher deleteMatcher = FRIEND_DELETE.matcher(path);
            if (deleteMatcher.matches()) {
                requireMethod(method, "DELETE");
                User current = requireCurrentUser(exchange);
                long friendId = parseId(deleteMatcher.group(1), "ID друга");
                friendService.removeFriend(current.id(), friendId);
                exchange.sendResponseHeaders(204, -1);
                exchange.close();
                return;
            }

            throw new ApiException(404, "NOT_FOUND", "Маршрут не найден: " + method + " " + path);
        } catch (ApiException e) {
            sendError(exchange, e.status(), e.code(), e.getMessage());
        } catch (Exception e) {
            log.error("Необработанная ошибка при обработке запроса", e);
            sendError(exchange, 500, "INTERNAL_ERROR", "Внутренняя ошибка сервера");
        }
    }

    private void handleRegister(HttpExchange exchange) throws IOException {
        JsonNode body = readJsonBody(exchange);
        JsonNode loginNode = body.get("login");
        if (loginNode == null || !loginNode.isTextual()) {
            throw new ApiException(400, "BAD_REQUEST", "Поле login обязательно и должно быть строкой");
        }

        String bodyCode = null;
        JsonNode codeNode = body.get("referralCode");
        if (codeNode != null && !codeNode.isNull()) {
            if (!codeNode.isTextual()) {
                throw new ApiException(400, "BAD_REQUEST", "Поле referralCode должно быть строкой");
            }
            bodyCode = codeNode.asText();
        }

        URI uri = exchange.getRequestURI();
        String queryCode = firstQueryParam(uri, "ref");
        if (queryCode == null) {
            queryCode = firstQueryParam(uri, "referralCode");
        }

        if (bodyCode != null && !bodyCode.isBlank() && queryCode != null && !queryCode.isBlank()
                && !bodyCode.trim().equals(queryCode.trim())) {
            throw new ApiException(400, "BAD_REQUEST",
                    "Реферальные коды в теле запроса и параметре ref не совпадают");
        }
        String referralCode = bodyCode != null && !bodyCode.isBlank() ? bodyCode : queryCode;

        RegistrationResult result = userService.register(loginNode.asText(), referralCode);
        sendJson(exchange, 200, fields(
                "id", result.id(),
                "login", result.login(),
                "referralCode", result.referralCode(),
                "referrerId", result.referrerId()
        ));
    }

    private User requireCurrentUser(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("X-User-Id");
        if (header == null || header.isBlank()) {
            throw new ApiException(401, "UNAUTHORIZED", "Заголовок X-User-Id обязателен");
        }
        long userId;
        try {
            userId = Long.parseLong(header.trim());
        } catch (NumberFormatException e) {
            throw new ApiException(401, "UNAUTHORIZED", "Некорректный заголовок X-User-Id");
        }
        if (userId <= 0) {
            throw new ApiException(401, "UNAUTHORIZED", "Некорректный заголовок X-User-Id");
        }
        return userService.findUser(userId)
                .orElseThrow(() -> new ApiException(401, "UNAUTHORIZED",
                        "Пользователь с X-User-Id=" + userId + " не найден"));
    }

    private JsonNode readJsonBody(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readAllBytes();
        if (bytes.length == 0) {
            throw new ApiException(400, "BAD_REQUEST", "Тело запроса должно содержать JSON-объект");
        }
        try {
            JsonNode node = objectMapper.readTree(bytes);
            if (node == null || !node.isObject()) {
                throw new ApiException(400, "BAD_REQUEST", "Тело запроса должно быть JSON-объектом");
            }
            return node;
        } catch (JsonProcessingException e) {
            throw new ApiException(400, "BAD_REQUEST", "Некорректный JSON в теле запроса");
        }
    }

    private void requireMethod(String actual, String expected) {
        if (!actual.equals(expected)) {
            throw new ApiException(405, "METHOD_NOT_ALLOWED",
                    "Метод " + actual + " не поддерживается, ожидается " + expected);
        }
    }

    private long parseId(String rawId, String fieldName) {
        try {
            long id = Long.parseLong(rawId);
            if (id <= 0) {
                throw new ApiException(400, "BAD_REQUEST", fieldName + " должен быть положительным числом");
            }
            return id;
        } catch (NumberFormatException e) {
            throw new ApiException(400, "BAD_REQUEST", "Некорректный " + fieldName);
        }
    }

    private Map<String, Object> friendRequestPayload(FriendRequest request) {
        return fields(
                "id", request.id(),
                "senderId", request.senderId(),
                "receiverId", request.receiverId(),
                "status", request.status().value()
        );
    }

    private void sendJson(HttpExchange exchange, int status, Object payload) {
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(payload);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        } catch (IOException e) {
            log.warn("Не удалось отправить HTTP-ответ", e);
            exchange.close();
        }
    }

    private void sendError(HttpExchange exchange, int status, String code, String message) {
        sendJson(exchange, status, fields(
                "status", status,
                "code", code,
                "message", message
        ));
    }

    private static String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        if (path.length() > 1 && path.endsWith("/")) {
            return path.substring(0, path.length() - 1);
        }
        return path;
    }

    private static String firstQueryParam(URI uri, String name) {
        String query = uri.getRawQuery();
        if (query == null || query.isEmpty()) {
            return null;
        }
        for (String pair : query.split("&")) {
            int separator = pair.indexOf('=');
            String key = separator >= 0 ? pair.substring(0, separator) : pair;
            String decodedKey = URLDecoder.decode(key, StandardCharsets.UTF_8);
            if (decodedKey.equals(name)) {
                String value = separator >= 0 ? pair.substring(separator + 1) : "";
                return URLDecoder.decode(value, StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static Map<String, Object> fields(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put((String) keyValues[i], keyValues[i + 1]);
        }
        return map;
    }
}
