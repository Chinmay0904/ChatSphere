package com.chatsphere.conversation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.List;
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

/** Phase 5 acceptance: group lifecycle, role enforcement, history and removed-member access. */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
class GroupFlowIT {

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
    void creatorBecomesAdminAndGroupIsVisibleToEveryMember() throws Exception {
        Account alice = register("group_alice", "Alice Group", "group-alice@example.com");
        Account bob = register("group_bob", "Bob Group", "group-bob@example.com");
        Account carol = register("group_carol", "Carol Group", "group-carol@example.com");

        MvcResult created = createGroup(alice, "Weekend hiking", "Trails and snacks",
                List.of(bob.userId(), carol.userId()));

        JsonNode group = body(created);
        String groupId = group.get("id").asText();
        assertThat(group.get("type").asText()).isEqualTo("GROUP");
        assertThat(group.get("currentUserRole").asText()).isEqualTo("ADMIN");
        assertThat(group.get("members")).hasSize(3);
        assertThat(group.get("participants")).hasSize(3);

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from conversation_participants where conversation_id = ?::uuid",
                Integer.class, groupId)).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject(
                "select role from conversation_participants where conversation_id = ?::uuid "
                        + "and user_id = ?::uuid", String.class, groupId, alice.userId()))
                .isEqualTo("ADMIN");
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from conversation_membership_periods where conversation_id = ?::uuid",
                Integer.class, groupId)).isEqualTo(3);

        mvc.perform(get("/api/v1/conversations").session(bob.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(groupId))
                .andExpect(jsonPath("$[0].title").value("Weekend hiking"))
                .andExpect(jsonPath("$[0].description").value("Trails and snacks"))
                .andExpect(jsonPath("$[0].currentUserRole").value("MEMBER"));
    }

    @Test
    void onlyAdminsCanUpdateManageMembersAndChangeRoles() throws Exception {
        Account alice = register("roles_alice", "Alice Roles", "roles-alice@example.com");
        Account bob = register("roles_bob", "Bob Roles", "roles-bob@example.com");
        Account carol = register("roles_carol", "Carol Roles", "roles-carol@example.com");
        String groupId = body(createGroup(alice, "Roles", null,
                List.of(bob.userId(), carol.userId()))).get("id").asText();

        mvc.perform(put("/api/v1/conversations/{id}", groupId)
                        .session(bob.session())
                        .cookie(bob.csrfCookie())
                        .header("X-XSRF-TOKEN", bob.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("title", "Hijacked"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://chatsphere.dev/problems/group-permission-denied"));

        mvc.perform(post("/api/v1/conversations/{id}/members", groupId)
                        .session(bob.session())
                        .cookie(bob.csrfCookie())
                        .header("X-XSRF-TOKEN", bob.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("userIds", List.of(carol.userId())))))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/api/v1/conversations/{id}/members/{userId}", groupId, carol.userId())
                        .session(bob.session())
                        .cookie(bob.csrfCookie())
                        .header("X-XSRF-TOKEN", bob.csrfToken()))
                .andExpect(status().isForbidden());

        // Promote Bob, then he can perform admin operations.
        mvc.perform(put("/api/v1/conversations/{id}/members/{userId}/role", groupId, bob.userId())
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("role", "ADMIN"))))
                .andExpect(status().isNoContent());

        mvc.perform(put("/api/v1/conversations/{id}", groupId)
                        .session(bob.session())
                        .cookie(bob.csrfCookie())
                        .header("X-XSRF-TOKEN", bob.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("title", "Renamed by Bob", "description", "New description"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed by Bob"))
                .andExpect(jsonPath("$.description").value("New description"));
    }

    @Test
    void lastAdminCannotLeaveOrBeDemoted() throws Exception {
        Account alice = register("last_alice", "Alice Last", "last-alice@example.com");
        Account bob = register("last_bob", "Bob Last", "last-bob@example.com");
        String groupId = body(createGroup(alice, "Last admin", null,
                List.of(bob.userId()))).get("id").asText();

        mvc.perform(post("/api/v1/conversations/{id}/leave", groupId)
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken()))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(put("/api/v1/conversations/{id}/members/{userId}/role", groupId, alice.userId())
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("role", "MEMBER"))))
                .andExpect(status().isUnprocessableEntity());

        // Promote Bob; now Alice can leave and Bob remains the admin.
        mvc.perform(put("/api/v1/conversations/{id}/members/{userId}/role", groupId, bob.userId())
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("role", "ADMIN"))))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/v1/conversations/{id}/leave", groupId)
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken()))
                .andExpect(status().isNoContent());

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from conversation_participants where conversation_id = ?::uuid",
                Integer.class, groupId)).isEqualTo(1);

        mvc.perform(get("/api/v1/conversations/{id}", groupId).session(alice.session()))
                .andExpect(status().isNotFound());
    }

    @Test
    void removedMemberKeepsOnlyTheirHistoricalWindowAndCannotSend() throws Exception {
        Account alice = register("rem_alice", "Alice Remove", "rem-alice@example.com");
        Account bob = register("rem_bob", "Bob Remove", "rem-bob@example.com");
        String groupId = body(createGroup(alice, "Bounded history", null,
                List.of(bob.userId()))).get("id").asText();

        send(alice, groupId, "Visible before removal");
        String firstMessageId = jdbcTemplate.queryForObject(
                "select id::text from messages where conversation_id = ?::uuid",
                String.class, groupId);

        mvc.perform(delete("/api/v1/conversations/{id}/members/{userId}", groupId, bob.userId())
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken()))
                .andExpect(status().isNoContent());

        send(alice, groupId, "Must stay private");

        // Historical read is allowed, but the future message is filtered by the access ceiling.
        mvc.perform(get("/api/v1/conversations/{id}/messages", groupId).session(bob.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value(firstMessageId))
                .andExpect(jsonPath("$.items[0].content").value("Visible before removal"));

        mvc.perform(get("/api/v1/conversations/{id}", groupId).session(bob.session()))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/v1/conversations/{id}/messages", groupId)
                        .session(bob.session())
                        .cookie(bob.csrfCookie())
                        .header("X-XSRF-TOKEN", bob.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendJson(UUID.randomUUID().toString(), "Not allowed")))
                .andExpect(status().isNotFound());

        Map<String, Object> period = jdbcTemplate.queryForMap(
                "select left_at, left_sequence, removal_reason, removed_by::text "
                        + "from conversation_membership_periods where conversation_id = ?::uuid "
                        + "and user_id = ?::uuid", groupId, bob.userId());
        assertThat(period.get("left_at")).isNotNull();
        assertThat(((Number) period.get("left_sequence")).longValue()).isEqualTo(1);
        assertThat(period.get("removal_reason")).isEqualTo("REMOVED");
        assertThat(period.get("removed_by")).isEqualTo(alice.userId());
    }

    @Test
    void addingMembersIsIdempotentAndGroupMessagesAreSingleRowsWithFixedRecipients() throws Exception {
        Account alice = register("add_alice", "Alice Add", "add-alice@example.com");
        Account bob = register("add_bob", "Bob Add", "add-bob@example.com");
        Account carol = register("add_carol", "Carol Add", "add-carol@example.com");
        String groupId = body(createGroup(alice, "Add members", null,
                List.of(bob.userId()))).get("id").asText();

        mvc.perform(post("/api/v1/conversations/{id}/members", groupId)
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("userIds", List.of(carol.userId(), carol.userId())))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(3));

        mvc.perform(post("/api/v1/conversations/{id}/members", groupId)
                        .session(alice.session())
                        .cookie(alice.csrfCookie())
                        .header("X-XSRF-TOKEN", alice.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(Map.of("userIds", List.of(carol.userId())))))
                .andExpect(status().isUnprocessableEntity());

        send(alice, groupId, "One record for everyone");

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from messages where conversation_id = ?::uuid", Integer.class,
                groupId)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                "select recipient_count from messages where conversation_id = ?::uuid",
                Integer.class, groupId)).isEqualTo(2);

        mvc.perform(get("/api/v1/conversations/{id}/messages", groupId).session(carol.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].recipientCount").value(2));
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

        return new Account((MockHttpSession) result.getRequest().getSession(false),
                browser.csrfCookie(), browser.csrfToken(), body(result).get("id").asText());
    }

    private MvcResult createGroup(Account creator, String title, String description,
                                  List<String> memberIds) throws Exception {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        if (description != null) payload.put("description", description);
        payload.put("memberIds", memberIds);

        return mvc.perform(post("/api/v1/conversations/groups")
                        .session(creator.session())
                        .cookie(creator.csrfCookie())
                        .header("X-XSRF-TOKEN", creator.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(write(payload)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private MvcResult send(Account sender, String conversationId, String content) throws Exception {
        return mvc.perform(post("/api/v1/conversations/{id}/messages", conversationId)
                        .session(sender.session())
                        .cookie(sender.csrfCookie())
                        .header("X-XSRF-TOKEN", sender.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendJson(UUID.randomUUID().toString(), content)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private String sendJson(String clientMessageId, String content) {
        return write(Map.of("clientMessageId", clientMessageId, "type", "TEXT", "content", content));
    }

    private Browser newBrowser() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();
        return new Browser(new MockHttpSession(), result.getResponse().getCookie("XSRF-TOKEN"),
                body(result).get("token").asText());
    }

    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
