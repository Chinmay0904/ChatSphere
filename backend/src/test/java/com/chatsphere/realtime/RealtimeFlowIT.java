package com.chatsphere.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Phase 4 acceptance against real PostgreSQL, real HTTP sessions and a real WebSocket server.
 *
 * <p>Accounts are created through the public HTTP API so the STOMP handshake uses the same
 * HttpOnly session cookie a browser would. The tests deliberately cover the failure paths:
 * unauthorized subscriptions, unauthorized sends, duplicate client ids, auto-expiring typing
 * and reconnect + REST sequence sync.</p>
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealtimeFlowIT {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // ------------------------------------------------------------------ messaging

    @Test
    void messagesArePersistedDeliveredOnceAndDuplicateEventsAreIdentifiable() throws Exception {
        Account alice = register("rt_a1");
        Account bob = register("rt_b1");
        String conversationId = createDirect(alice, bob.userId());

        Connection a = connect(alice);
        Connection b = connect(bob);

        try {
            BlockingQueue<JsonNode> bobInbox = subscribe(b.session(), "/user/queue/messages");
            String clientMessageId = UUID.randomUUID().toString();

            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", clientMessageId,
                    "type", "TEXT",
                    "content", "Realtime hello"));

            JsonNode first = await(bobInbox,
                    node -> "MESSAGE_CREATED".equals(node.path("type").asText())
                            && "Realtime hello".equals(node.path("message").path("content").asText()));

            String messageId = first.path("message").path("id").asText();
            assertThat(messageId).isNotBlank();
            assertThat(first.path("message").path("sequenceNumber").asLong()).isEqualTo(1);
            assertThat(first.path("message").path("sender").path("username").asText())
                    .isEqualTo(alice.username());

            Integer rows = jdbcTemplate.queryForObject(
                    "select count(*) from messages where conversation_id = ?::uuid", Integer.class,
                    conversationId);
            assertThat(rows).isEqualTo(1);

            // Retrying the same client id must not create a second row. The duplicate transport
            // event carries the same durable message id, which is what clients deduplicate on.
            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", clientMessageId,
                    "type", "TEXT",
                    "content", "Realtime hello"));

            JsonNode duplicate = await(bobInbox,
                    node -> "MESSAGE_CREATED".equals(node.path("type").asText())
                            && messageId.equals(node.path("message").path("id").asText()));

            assertThat(duplicate.path("message").path("id").asText()).isEqualTo(messageId);
            assertThat(duplicate.path("eventId").asText())
                    .isNotEqualTo(first.path("eventId").asText());

            Integer afterRetry = jdbcTemplate.queryForObject(
                    "select count(*) from messages where conversation_id = ?::uuid", Integer.class,
                    conversationId);
            assertThat(afterRetry).isEqualTo(1);
        } finally {
            close(a);
            close(b);
        }
    }

    // ------------------------------------------------------------------ typing / presence / receipts

    @Test
    void typingExpiresPresenceTracksSessionsAndReceiptsPersist() throws Exception {
        Account alice = register("rt_a2");
        Account bob = register("rt_b2");
        String conversationId = createDirect(alice, bob.userId());

        Connection a = connect(alice);
        Connection b = connect(bob);

        try {
            BlockingQueue<JsonNode> bobTyping = subscribe(b.session(),
                    RealtimeDestinations.USER_TYPING);
            BlockingQueue<JsonNode> aliceReceipts = subscribe(a.session(),
                    RealtimeDestinations.USER_RECEIPTS);
            BlockingQueue<JsonNode> alicePresence = subscribe(a.session(),
                    RealtimeDestinations.USER_PRESENCE);
            BlockingQueue<JsonNode> bobPresence = subscribe(a.session(),
                    RealtimeDestinations.presence(UUID.fromString(bob.userId())));
            BlockingQueue<JsonNode> bobInbox = subscribe(b.session(), RealtimeDestinations.USER_MESSAGES);

            // Initial presence snapshot: B connected before A subscribed to the topic.
            sendJson(a.session(), RealtimeDestinations.PRESENCE_STATUS, Map.of("userId", bob.userId()));
            JsonNode online = await(alicePresence,
                    node -> "PRESENCE".equals(node.path("type").asText()));
            assertThat(online.path("presence").path("status").asText()).isEqualTo("ONLINE");
            assertThat(online.path("presence").path("sessionCount").asInt()).isPositive();

            // Typing START is broadcast without persistence and is auto-stopped by the server.
            sendJson(a.session(), RealtimeDestinations.TYPING, Map.of(
                    "conversationId", conversationId,
                    "typing", true));

            JsonNode started = await(bobTyping,
                    node -> "TYPING_STARTED".equals(node.path("type").asText()));
            assertThat(started.path("typing").path("userId").asText()).isEqualTo(alice.userId());

            JsonNode stopped = await(bobTyping,
                    node -> "TYPING_STOPPED".equals(node.path("type").asText()),
                    Duration.ofSeconds(8));
            assertThat(stopped.path("typing").path("userId").asText()).isEqualTo(alice.userId());

            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "Receipt me"));
            JsonNode deliveredMessage = await(bobInbox,
                    node -> "Receipt me".equals(node.path("message").path("content").asText()));
            String messageId = deliveredMessage.path("message").path("id").asText();

            sendJson(b.session(), RealtimeDestinations.DELIVERED, Map.of(
                    "conversationId", conversationId,
                    "upToSequence", 1));

            JsonNode delivered = await(aliceReceipts,
                    node -> "RECEIPT".equals(node.path("type").asText())
                            && "DELIVERED".equals(node.path("receipt").path("status").asText()));
            assertThat(delivered.path("receipt").path("upToSequence").asLong()).isEqualTo(1);

            Integer deliveredRows = jdbcTemplate.queryForObject(
                    "select count(*) from message_receipts where message_id = ?::uuid "
                            + "and delivered_at is not null", Integer.class, messageId);
            assertThat(deliveredRows).isEqualTo(1);

            sendJson(b.session(), RealtimeDestinations.READ, Map.of(
                    "conversationId", conversationId,
                    "upToSequence", 1));

            JsonNode read = await(aliceReceipts,
                    node -> "RECEIPT".equals(node.path("type").asText())
                            && "READ".equals(node.path("receipt").path("status").asText()));
            assertThat(read.path("receipt").path("readCount").asInt()).isEqualTo(1);

            Map<String, Object> receipt = jdbcTemplate.queryForMap(
                    "select delivered_at, read_at from message_receipts where message_id = ?::uuid "
                            + "and user_id = ?::uuid", messageId, bob.userId());
            assertThat(receipt.get("delivered_at")).isNotNull();
            assertThat(receipt.get("read_at")).isNotNull();

            // Disconnect is observed by the other user, and the DB mirror is updated.
            b.session().disconnect();
            JsonNode offline = await(bobPresence,
                    node -> "PRESENCE".equals(node.path("type").asText())
                            && "OFFLINE".equals(node.path("presence").path("status").asText()));
            assertThat(offline.path("presence").path("userId").asText()).isEqualTo(bob.userId());

            assertThat(jdbcTemplate.queryForObject(
                    "select status from users where id = ?::uuid", String.class, bob.userId()))
                    .isEqualTo("OFFLINE");
        } finally {
            close(a);
            close(b);
        }
    }

    // ------------------------------------------------------------------ authorization

    @Test
    void unauthorizedSubscriptionsAndSendsAreRejected() throws Exception {
        Account alice = register("rt_a3");
        Account bob = register("rt_b3");
        Account stranger = register("rt_s3");
        String conversationId = createDirect(alice, bob.userId());

        CountDownLatch rejected = new CountDownLatch(1);
        StompSessionHandlerAdapter failingHandler = new StompSessionHandlerAdapter() {
            @Override
            public void handleTransportError(StompSession session, Throwable exception) {
                rejected.countDown();
            }

            @Override
            public void handleException(StompSession session,
                                        org.springframework.messaging.simp.stomp.StompCommand command,
                                        StompHeaders headers, byte[] payload, Throwable exception) {
                rejected.countDown();
            }
        };

        Connection intruder = connect(stranger, failingHandler);
        try {
            intruder.session().subscribe(
                    RealtimeDestinations.conversation(UUID.fromString(conversationId)),
                    new NoopFrameHandler());

            assertThat(rejected.await(5, TimeUnit.SECONDS))
                    .as("a non-member subscription must terminate the STOMP session")
                    .isTrue();
        } finally {
            close(intruder);
        }

        // A second connection survives to prove that unauthorized SEND is rejected per frame.
        Connection sender = connect(stranger);
        try {
            BlockingQueue<JsonNode> errors = subscribe(sender.session(),
                    RealtimeDestinations.USER_ERRORS);

            sendJson(sender.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "Should never persist"));

            JsonNode error = await(errors,
                    node -> "ERROR".equals(node.path("type").asText()));
            assertThat(error.path("error").path("message").asText()).contains("not found");

            Integer rows = jdbcTemplate.queryForObject(
                    "select count(*) from messages where conversation_id = ?::uuid", Integer.class,
                    conversationId);
            assertThat(rows).isZero();
        } finally {
            close(sender);
        }
    }

    // ------------------------------------------------------------------ reconnect

    @Test
    void reconnectRestoresDeliveryAndMissedMessagesComeFromTheRestSequenceCursor() throws Exception {
        Account alice = register("rt_a4");
        Account bob = register("rt_b4");
        String conversationId = createDirect(alice, bob.userId());

        Connection a = connect(alice);
        Connection b = connect(bob);

        try {
            BlockingQueue<JsonNode> bobInbox = subscribe(b.session(), RealtimeDestinations.USER_MESSAGES);

            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "Before disconnect"));
            await(bobInbox,
                    node -> "Before disconnect".equals(node.path("message").path("content").asText()));

            b.session().disconnect();
            Thread.sleep(500);

            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "While offline"));
            Thread.sleep(500);

            // Reconnect with the same authenticated HTTP session. The socket itself replays
            // nothing; history comes from the existing sequence cursor.
            Connection reconnected = connect(bob);
            try {
                JsonNode history = getJson(bob, "/api/v1/conversations/" + conversationId + "/messages");
                assertThat(history.path("items")).hasSize(2);
                assertThat(history.path("items").get(1).path("content").asText())
                        .isEqualTo("While offline");

                BlockingQueue<JsonNode> resumed = subscribe(reconnected.session(),
                        RealtimeDestinations.USER_MESSAGES);
                sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                        "conversationId", conversationId,
                        "clientMessageId", UUID.randomUUID().toString(),
                        "type", "TEXT",
                        "content", "After reconnect"));

                JsonNode after = await(resumed,
                        node -> "After reconnect".equals(
                                node.path("message").path("content").asText()));
                assertThat(after.path("message").path("sequenceNumber").asLong()).isEqualTo(3);
            } finally {
                close(reconnected);
            }
        } finally {
            close(a);
            close(b);
        }
    }

    // ------------------------------------------------------------------ group receipts

    @Test
    void groupReceiptsTrackEachRecipientInsteadOfOneGlobalRead() throws Exception {
        Account alice = register("rt_a5");
        Account bob = register("rt_b5");
        Account carol = register("rt_c5");
        String conversationId = createGroup(alice, List.of(bob, carol));

        Connection a = connect(alice);
        Connection b = connect(bob);
        Connection c = connect(carol);

        try {
            BlockingQueue<JsonNode> aliceReceipts = subscribe(a.session(),
                    RealtimeDestinations.USER_RECEIPTS);
            BlockingQueue<JsonNode> bobInbox = subscribe(b.session(), RealtimeDestinations.USER_MESSAGES);
            BlockingQueue<JsonNode> carolInbox = subscribe(c.session(), RealtimeDestinations.USER_MESSAGES);

            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "Team update"));

            JsonNode delivered = await(bobInbox,
                    node -> "Team update".equals(node.path("message").path("content").asText()));
            await(carolInbox,
                    node -> "Team update".equals(node.path("message").path("content").asText()));
            String messageId = delivered.path("message").path("id").asText();

            sendJson(b.session(), RealtimeDestinations.READ, Map.of(
                    "conversationId", conversationId,
                    "upToSequence", 1));

            JsonNode receipt = await(aliceReceipts,
                    node -> "RECEIPT".equals(node.path("type").asText())
                            && "READ".equals(node.path("receipt").path("status").asText()));

            assertThat(receipt.path("receipt").path("recipientCount").asInt()).isEqualTo(2);
            assertThat(receipt.path("receipt").path("readCount").asInt()).isEqualTo(1);
            assertThat(receipt.path("receipt").path("deliveredCount").asInt()).isGreaterThanOrEqualTo(1);

            Integer readRows = jdbcTemplate.queryForObject(
                    "select count(*) from message_receipts where message_id = ?::uuid "
                            + "and read_at is not null", Integer.class, messageId);
            assertThat(readRows).isEqualTo(1);

            // The sender never gets a receipt row for their own message.
            Integer senderRows = jdbcTemplate.queryForObject(
                    "select count(*) from message_receipts where message_id = ?::uuid "
                            + "and user_id = ?::uuid", Integer.class, messageId, alice.userId());
            assertThat(senderRows).isZero();
        } finally {
            close(a);
            close(b);
            close(c);
        }
    }

    @Test
    void removedGroupMemberStopsReceivingAndCannotSend() throws Exception {
        Account alice = register("rt_a6");
        Account bob = register("rt_b6");
        String conversationId = createGroupHttp(alice, List.of(bob));

        Connection a = connect(alice);
        Connection b = connect(bob);

        try {
            BlockingQueue<JsonNode> bobInbox = subscribe(b.session(), RealtimeDestinations.USER_MESSAGES);
            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "Before removal"));
            await(bobInbox,
                    node -> "Before removal".equals(node.path("message").path("content").asText()));

            HttpResponse<String> removed = delete(alice,
                    "/api/v1/conversations/" + conversationId + "/members/" + bob.userId());
            assertThat(removed.statusCode()).as(removed.body()).isEqualTo(204);

            sendJson(a.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "After removal"));

            // The active roster, not the stale socket subscription, decides delivery.
            expectNo(bobInbox,
                    node -> "After removal".equals(node.path("message").path("content").asText()),
                    Duration.ofSeconds(2));

            BlockingQueue<JsonNode> bobErrors = subscribe(b.session(), RealtimeDestinations.USER_ERRORS);
            sendJson(b.session(), RealtimeDestinations.SEND, Map.of(
                    "conversationId", conversationId,
                    "clientMessageId", UUID.randomUUID().toString(),
                    "type", "TEXT",
                    "content", "Not allowed"));
            await(bobErrors, node -> "ERROR".equals(node.path("type").asText()));

            JsonNode conversations = getJson(bob, "/api/v1/conversations");
            assertThat(conversations).allMatch(node ->
                    !conversationId.equals(node.path("id").asText()));
        } finally {
            close(a);
            close(b);
        }
    }

    // ------------------------------------------------------------------ client helpers

    private record Account(HttpClient http, CookieManager cookies, String userId, String username) {
    }

    private record Connection(WebSocketStompClient client, StompSession session) {
    }

    private Account register(String usernamePrefix) throws Exception {
        String username = usernamePrefix + "_" + UUID.randomUUID().toString().substring(0, 8);
        CookieManager cookies = new CookieManager();
        HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

        http.send(HttpRequest.newBuilder(uri("/api/v1/auth/csrf"))
                .header("Accept", "application/json").GET().build(),
                HttpResponse.BodyHandlers.ofString());

        String csrf = cookie(cookies, "XSRF-TOKEN");
        String payload = objectMapper.writeValueAsString(Map.of(
                "username", username,
                "displayName", "Realtime " + username,
                "email", username + "@example.com",
                "password", "S3cure!pass"));

        HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/v1/auth/register"))
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .header("Accept", "application/json")
                        .header("X-XSRF-TOKEN", csrf)
                        .POST(HttpRequest.BodyPublishers.ofString(payload)).build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        JsonNode body = objectMapper.readTree(response.body());
        return new Account(http, cookies, body.path("id").asText(), username);
    }

    private String createDirect(Account caller, String otherUserId) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of("userId", otherUserId));
        HttpResponse<String> response = post(caller, "/api/v1/conversations/direct", payload);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return objectMapper.readTree(response.body()).path("id").asText();
    }

    private String createGroupHttp(Account owner, List<Account> members) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", "Realtime group");
        payload.put("memberIds", members.stream().map(Account::userId).toList());
        HttpResponse<String> response = post(owner, "/api/v1/conversations/groups",
                objectMapper.writeValueAsString(payload));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(201);
        return objectMapper.readTree(response.body()).path("id").asText();
    }

    private String createGroup(Account owner, List<Account> members) {
        UUID conversationId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into conversations (id, type, title, created_by) values (?, 'GROUP', ?, ?)",
                conversationId, "Realtime group", UUID.fromString(owner.userId()));

        jdbcTemplate.update("insert into conversation_participants (conversation_id, user_id, role) "
                + "values (?, ?, 'OWNER')", conversationId, UUID.fromString(owner.userId()));
        for (Account member : members) {
            jdbcTemplate.update("insert into conversation_participants (conversation_id, user_id, role) "
                    + "values (?, ?, 'MEMBER')", conversationId, UUID.fromString(member.userId()));
        }

        return conversationId.toString();
    }

    private JsonNode getJson(Account account, String path) throws Exception {
        HttpResponse<String> response = account.http().send(
                HttpRequest.newBuilder(uri(path)).header("Accept", "application/json").GET().build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return objectMapper.readTree(response.body());
    }

    private HttpResponse<String> post(Account account, String path, String body) throws Exception {
        String csrf = cookie(account.cookies(), "XSRF-TOKEN");
        return account.http().send(HttpRequest.newBuilder(uri(path))
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .header("Accept", "application/json")
                        .header("X-XSRF-TOKEN", csrf)
                        .POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> delete(Account account, String path) throws Exception {
        String csrf = cookie(account.cookies(), "XSRF-TOKEN");
        return account.http().send(HttpRequest.newBuilder(uri(path))
                        .header("Accept", "application/json")
                        .header("X-XSRF-TOKEN", csrf)
                        .DELETE().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private Connection connect(Account account) throws Exception {
        return connect(account, new StompSessionHandlerAdapter() {
        });
    }

    private Connection connect(Account account, StompSessionHandlerAdapter handler) throws Exception {
        WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
        headers.add(HttpHeaders.COOKIE, "CHATSPHERE_SESSION=" + cookie(account.cookies(), "CHATSPHERE_SESSION"));

        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(objectMapper);
        client.setMessageConverter(converter);

        StompSession session = client
                .connectAsync("ws://localhost:" + port + "/ws", headers, handler)
                .get(10, TimeUnit.SECONDS);

        return new Connection(client, session);
    }

    private void close(Connection connection) {
        try {
            if (connection.session().isConnected()) {
                connection.session().disconnect();
            }
        } catch (RuntimeException ignored) {
            // Already closed by the server (expected for rejected subscriptions).
        }
        connection.client().stop();
    }

    private BlockingQueue<JsonNode> subscribe(StompSession session, String destination) {
        BlockingQueue<JsonNode> queue = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public java.lang.reflect.Type getPayloadType(StompHeaders headers) {
                return JsonNode.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                if (payload instanceof JsonNode node) {
                    queue.add(node);
                } else {
                    try {
                        queue.add(objectMapper.readTree(String.valueOf(payload)));
                    } catch (Exception ex) {
                        fail("Unable to parse STOMP payload", ex);
                    }
                }
            }
        });
        return queue;
    }

    private void sendJson(StompSession session, String destination, Map<String, Object> payload)
            throws Exception {
        StompHeaders headers = new StompHeaders();
        headers.setDestination(destination);
        headers.setContentType(MediaType.APPLICATION_JSON);
        session.send(headers, payload);
    }

    private JsonNode await(BlockingQueue<JsonNode> queue, NodeCondition condition) throws Exception {
        return await(queue, condition, TIMEOUT);
    }

    private void expectNo(BlockingQueue<JsonNode> queue, NodeCondition condition, Duration timeout)
            throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();

        while (System.nanoTime() < deadline) {
            JsonNode next = queue.poll(100, TimeUnit.MILLISECONDS);
            if (next != null && condition.matches(next)) {
                fail("Unexpected STOMP event after membership removal");
            }
        }
    }

    private JsonNode await(BlockingQueue<JsonNode> queue, NodeCondition condition, Duration timeout)
            throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();

        while (System.nanoTime() < deadline) {
            JsonNode next = queue.poll(200, TimeUnit.MILLISECONDS);
            if (next != null && condition.matches(next)) {
                return next;
            }
        }

        fail("Timed out waiting for a STOMP event");
        return null;
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private String cookie(CookieManager cookies, String name) {
        return cookies.getCookieStore().getCookies().stream()
                .filter(cookie -> cookie.getName().equals(name))
                .map(java.net.HttpCookie::getValue)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing cookie " + name));
    }

    @FunctionalInterface
    private interface NodeCondition {
        boolean matches(JsonNode node);
    }

    private static final class NoopFrameHandler implements StompFrameHandler {
        @Override
        public java.lang.reflect.Type getPayloadType(StompHeaders headers) {
            return String.class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
        }
    }
}
