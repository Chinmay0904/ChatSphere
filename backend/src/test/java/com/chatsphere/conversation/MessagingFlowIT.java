package com.chatsphere.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Phase 3 acceptance: direct thread lifecycle, persistence, ordering, idempotency, pagination
 * and participant-only authorization, against real PostgreSQL and the real security chain.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
class MessagingFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void directConversationIsCreatedOnceAndReusedByBothParticipants() throws Exception {
        Account alice = register("alice", "Alice Rivera", "alice@example.com");
        Account bob = register("bob", "Bob Chen", "bob@example.com");

        String firstId = createDirect(alice, bob.userId());
        String secondId = createDirect(alice, bob.userId());
        String reverseId = createDirect(bob, alice.userId());

        assertThat(secondId).isEqualTo(firstId);
        assertThat(reverseId).isEqualTo(firstId);

        Integer conversations = jdbcTemplate.queryForObject(
                "select count(*) from conversations where direct_key = ?", Integer.class,
                directKey(alice.userId(), bob.userId()));
        Integer participants = jdbcTemplate.queryForObject(
                "select count(*) from conversation_participants where conversation_id = ?::uuid",
                Integer.class, firstId);
        assertThat(conversations).isEqualTo(1);
        assertThat(participants).isEqualTo(2);

        String directKey = jdbcTemplate.queryForObject(
                "select direct_key from conversations where id = ?::uuid", String.class, firstId);
        assertThat(directKey).isEqualTo(directKey(alice.userId(), bob.userId()));
    }

    @Test
    void messageIsPersistedAndRetrievableByTheOtherParticipant() throws Exception {
        Account alice = register("alice2", "Alice Rivera", "alice2@example.com");
        Account bob = register("bob2", "Bob Chen", "bob2@example.com");
        String conversationId = createDirect(alice, bob.userId());

        String clientMessageId = UUID.randomUUID().toString();
        MvcResult sent = send(alice, conversationId, clientMessageId, "Hello Bob, this is persisted.");
        String messageId = body(sent).get("id").asText();

        assertThat(body(sent).get("sequenceNumber").asLong()).isEqualTo(1);
        assertThat(body(sent).get("status").asText()).isEqualTo("SENT");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select content, sequence_number from messages where id = ?::uuid", messageId);
        assertThat(row.get("content")).isEqualTo("Hello Bob, this is persisted.");
        assertThat(((Number) row.get("sequence_number")).longValue()).isEqualTo(1);

        // Bob signs in later, in a brand-new browser session, and sees the stored message.
        Account bobLater = login("bob2", "bob2@example.com", "S3cure!pass");
        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(bobLater.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(messageId))
                .andExpect(jsonPath("$.items[0].content").value("Hello Bob, this is persisted."))
                .andExpect(jsonPath("$.items[0].sender.username").value("alice2"))
                .andExpect(jsonPath("$.hasMore").value(false));

        // A reload is just another GET; history survives.
        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(bobLater.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    @Test
    void duplicateSubmissionDoesNotCreateDuplicateRecords() throws Exception {
        Account alice = register("alice3", "Alice Rivera", "alice3@example.com");
        Account bob = register("bob3", "Bob Chen", "bob3@example.com");
        String conversationId = createDirect(alice, bob.userId());
        String clientMessageId = UUID.randomUUID().toString();

        MvcResult first = send(alice, conversationId, clientMessageId, "Only once");
        MvcResult retry = send(alice, conversationId, clientMessageId, "Only once");

        assertThat(body(retry).get("id").asText())
                .isEqualTo(body(first).get("id").asText());

        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from messages where conversation_id = ?::uuid", Integer.class,
                conversationId);
        assertThat(count).isEqualTo(1);
    }

    @Test
    void historyIsPaginatedWithASequenceCursor() throws Exception {
        Account alice = register("alice4", "Alice Rivera", "alice4@example.com");
        Account bob = register("bob4", "Bob Chen", "bob4@example.com");
        String conversationId = createDirect(alice, bob.userId());

        for (int index = 1; index <= 5; index++) {
            send(alice, conversationId, UUID.randomUUID().toString(), "Message " + index);
        }

        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(alice.session())
                        .param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].sequenceNumber").value(4))
                .andExpect(jsonPath("$.items[1].sequenceNumber").value(5))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andExpect(jsonPath("$.nextCursor").value("4"));

        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(alice.session())
                        .param("limit", "2")
                        .param("beforeSeq", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].sequenceNumber").value(2))
                .andExpect(jsonPath("$.items[1].sequenceNumber").value(3))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andExpect(jsonPath("$.nextCursor").value("2"));

        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(alice.session())
                        .param("limit", "2")
                        .param("beforeSeq", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].sequenceNumber").value(1))
                .andExpect(jsonPath("$.hasMore").value(false))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());
    }

    @Test
    void unauthorizedUsersCannotReadOrWriteConversationMessages() throws Exception {
        Account alice = register("alice5", "Alice Rivera", "alice5@example.com");
        Account bob = register("bob5", "Bob Chen", "bob5@example.com");
        Account stranger = register("stranger", "Sam Stranger", "stranger@example.com");
        String conversationId = createDirect(alice, bob.userId());
        send(alice, conversationId, UUID.randomUUID().toString(), "Private message");

        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(stranger.session()))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/conversations/{id}", conversationId)
                        .session(stranger.session()))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/conversations/{id}/messages", conversationId)
                        .session(stranger.session())
                        .cookie(stranger.csrfCookie())
                        .header("X-XSRF-TOKEN", stranger.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendJson(UUID.randomUUID().toString(), "Not allowed")))
                .andExpect(status().isNotFound());

        // The stranger's conversation list never includes the thread.
        mvc.perform(get("/api/v1/conversations").session(stranger.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // Anonymous callers are rejected before the controller.
        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unreadCountsFollowTheParticipantsReadMarker() throws Exception {
        Account alice = register("alice6", "Alice Rivera", "alice6@example.com");
        Account bob = register("bob6", "Bob Chen", "bob6@example.com");
        String conversationId = createDirect(alice, bob.userId());

        send(alice, conversationId, UUID.randomUUID().toString(), "First");
        send(alice, conversationId, UUID.randomUUID().toString(), "Second");

        mvc.perform(get("/api/v1/conversations").session(bob.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(conversationId))
                .andExpect(jsonPath("$[0].unreadCount").value(2))
                .andExpect(jsonPath("$[0].lastMessage.content").value("Second"))
                .andExpect(jsonPath("$[0].otherUser.username").value("alice6"));

        // The sender has nothing unread in their own thread.
        mvc.perform(get("/api/v1/conversations").session(alice.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unreadCount").value(0));

        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(bob.session()))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/conversations/{id}/read", conversationId)
                        .session(bob.session())
                        .cookie(bob.csrfCookie())
                        .header("X-XSRF-TOKEN", bob.csrfToken()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/conversations").session(bob.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].unreadCount").value(0));
    }

    @Test
    void orderingIsAssignedByTheServerNotTheClient() throws Exception {
        Account alice = register("alice7", "Alice Rivera", "alice7@example.com");
        Account bob = register("bob7", "Bob Chen", "bob7@example.com");
        String conversationId = createDirect(alice, bob.userId());

        for (int index = 1; index <= 3; index++) {
            send(alice, conversationId, UUID.randomUUID().toString(), "Ordered " + index);
        }

        mvc.perform(get("/api/v1/conversations/{id}/messages", conversationId)
                        .session(bob.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].sequenceNumber").value(1))
                .andExpect(jsonPath("$.items[1].sequenceNumber").value(2))
                .andExpect(jsonPath("$.items[2].sequenceNumber").value(3))
                .andExpect(jsonPath("$.items[0].content").value("Ordered 1"))
                .andExpect(jsonPath("$.items[2].content").value("Ordered 3"));
    }

    @Test
    void conversationCreationValidatesTheTarget() throws Exception {
        Account alice = register("alice8", "Alice Rivera", "alice8@example.com");

        mvc.perform(post("/api/v1/conversations/direct")
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("userId", alice.userId()))))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(post("/api/v1/conversations/direct")
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("userId", UUID.randomUUID().toString()))))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/conversations").session(alice.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ------------------------------------------------------------------ helpers

    private record Account(MockHttpSession session, Cookie csrfCookie, String csrfToken,
                           String userId) {
    }

    private record Browser(MockHttpSession session, Cookie csrfCookie, String csrfToken) {
    }

    private Account register(String username, String displayName, String email) throws Exception {
        Browser browser = newBrowser();
        MvcResult result = mvc.perform(post("/api/v1/auth/register")
                        .session(browser.session())
                        .cookie(browser.csrfCookie())
                        .header("X-XSRF-TOKEN", browser.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of(
                                "username", username,
                                "displayName", displayName,
                                "email", email,
                                "password", "S3cure!pass"))))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode body = body(result);
        return new Account((MockHttpSession) result.getRequest().getSession(false),
                browser.csrfCookie(), browser.csrfToken(), body.get("id").asText());
    }

    private Account login(String username, String email, String password) throws Exception {
        Browser browser = newBrowser();
        MvcResult result = mvc.perform(post("/api/v1/auth/login")
                        .cookie(browser.csrfCookie())
                        .header("X-XSRF-TOKEN", browser.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("identifier", username, "password", password))))
                .andExpect(status().isOk())
                .andReturn();

        return new Account((MockHttpSession) result.getRequest().getSession(false),
                browser.csrfCookie(), browser.csrfToken(),
                body(result).get("id").asText());
    }

    private String createDirect(Account caller, String otherUserId) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/conversations/direct")
                        .session(caller.session())
                        .cookie(caller.csrfCookie())
                        .header("X-XSRF-TOKEN", caller.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("userId", otherUserId))))
                .andExpect(status().isOk())
                .andReturn();

        return body(result).get("id").asText();
    }

    private MvcResult send(Account sender, String conversationId, String clientMessageId,
                           String content) throws Exception {
        return mvc.perform(post("/api/v1/conversations/{id}/messages", conversationId)
                        .session(sender.session())
                        .cookie(sender.csrfCookie())
                        .header("X-XSRF-TOKEN", sender.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendJson(clientMessageId, content)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String sendJson(String clientMessageId, String content) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("clientMessageId", clientMessageId);
        body.put("type", "TEXT");
        body.put("content", content);
        return write(body);
    }

    private Browser newBrowser() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = body(result);
        return new Browser(new MockHttpSession(), result.getResponse().getCookie("XSRF-TOKEN"),
                body.get("token").asText());
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String write(Map<String, String> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private String directKey(String first, String second) {
        return first.compareTo(second) <= 0 ? first + ":" + second : second + ":" + first;
    }
}
