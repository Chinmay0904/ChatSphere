package com.chatsphere.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.Map;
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
 * Security acceptance tests against a real PostgreSQL schema and the real filter chain.
 * Every request carries a real CSRF token, exactly as the SPA does.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private record Browser(MockHttpSession session, Cookie csrfCookie, String csrfToken) {
    }

    // ------------------------------------------------------------------ auth happy path

    @Test
    void registerCreatesAccountHashesPasswordAndStartsSession() throws Exception {
        Browser browser = newBrowser();

        MvcResult result = mvc.perform(post("/api/v1/auth/register")
                        .session(browser.session())
                        .cookie(browser.csrfCookie())
                        .header("X-XSRF-TOKEN", browser.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("maya", "Maya Chen", "maya@example.com", "S3cure!pass")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("maya"))
                .andExpect(jsonPath("$.displayName").value("Maya Chen"))
                .andExpect(jsonPath("$.email").value("maya@example.com"))
                .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();

        String hash = jdbcTemplate.queryForObject(
                "select password_hash from users where username = ?", String.class, "maya");
        assertThat(hash).startsWith("$2");
        assertThat(hash).doesNotContain("S3cure!pass");
        assertThat(result.getResponse().getContentAsString()).doesNotContain("S3cure!pass");

        // Registration signs the new account in.
        mvc.perform(get("/api/v1/users/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("maya"));
    }

    @Test
    void duplicateEmailAndUsernameAreRejected() throws Exception {
        register("dup", "Dup User", "dup@example.com");

        Browser browser = newBrowser();
        mvc.perform(post("/api/auth/register")
                        .cookie(browser.csrfCookie())
                        .header("X-XSRF-TOKEN", browser.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("another", "Another", "DUP@example.com", "S3cure!pass")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0].field").value("email"));

        mvc.perform(post("/api/auth/register")
                        .cookie(browser.csrfCookie())
                        .header("X-XSRF-TOKEN", browser.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("DuP", "Another", "another@example.com", "S3cure!pass")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0].field").value("username"));
    }

    @Test
    void loginAcceptsEmailOrUsernameAndRejectsBadCredentials() throws Exception {
        register("kaito", "Kaito Tanaka", "kaito@example.com");

        Browser byEmail = newBrowser();
        mvc.perform(post("/api/v1/auth/login")
                        .cookie(byEmail.csrfCookie())
                        .header("X-XSRF-TOKEN", byEmail.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("kaito@example.com", "S3cure!pass")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("kaito"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        Browser byUsername = newBrowser();
        mvc.perform(post("/api/v1/auth/login")
                        .cookie(byUsername.csrfCookie())
                        .header("X-XSRF-TOKEN", byUsername.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("kaito", "S3cure!pass")))
                .andExpect(status().isOk());

        Browser wrongPassword = newBrowser();
        MvcResult wrong = mvc.perform(post("/api/v1/auth/login")
                        .cookie(wrongPassword.csrfCookie())
                        .header("X-XSRF-TOKEN", wrongPassword.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("kaito", "WrongPass1")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("https://chatsphere.dev/problems/invalid-credentials"))
                .andReturn();

        Browser unknownAccount = newBrowser();
        MvcResult unknown = mvc.perform(post("/api/v1/auth/login")
                        .cookie(unknownAccount.csrfCookie())
                        .header("X-XSRF-TOKEN", unknownAccount.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("nobody-here", "WrongPass1")))
                .andExpect(status().isUnauthorized())
                .andReturn();

        // No account enumeration: unknown account and wrong password return identical detail.
        JsonNode wrongBody = objectMapper.readTree(wrong.getResponse().getContentAsString());
        JsonNode unknownBody = objectMapper.readTree(unknown.getResponse().getContentAsString());
        assertThat(unknownBody.get("detail").asText())
                .isEqualTo(wrongBody.get("detail").asText());
        assertThat(unknownBody.get("type").asText()).isEqualTo(wrongBody.get("type").asText());
    }

    @Test
    void unauthenticatedRequestsAreRejectedWithProblemJson() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("https://chatsphere.dev/problems/unauthenticated"));

        mvc.perform(get("/api/users/search").param("q", "a"))
                .andExpect(status().isUnauthorized());

        mvc.perform(put("/api/v1/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"Hacked\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mutationsWithoutCsrfAreRejected() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("anyone", "S3cure!pass")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://chatsphere.dev/problems/forbidden"));
    }

    @Test
    void suspendedAccountCannotSignIn() throws Exception {
        register("lena", "Lena Fischer", "lena@example.com");
        jdbcTemplate.update("update users set account_status = 'SUSPENDED' where username = 'lena'");

        Browser browser = newBrowser();
        mvc.perform(post("/api/v1/auth/login")
                        .cookie(browser.csrfCookie())
                        .header("X-XSRF-TOKEN", browser.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("lena", "S3cure!pass")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("https://chatsphere.dev/problems/account-suspended"));
    }

    @Test
    void logoutInvalidatesTheSession() throws Exception {
        Session user = register("sam", "Sam Okafor", "sam@example.com");

        mvc.perform(get("/api/v1/users/me").session(user.session()))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/auth/logout")
                        .session(user.session())
                        .cookie(user.csrfCookie())
                        .header("X-XSRF-TOKEN", user.csrfToken()))
                .andExpect(status().isNoContent());

        assertThat(user.session().isInvalid()).isTrue();

        // No session id to present: the protected endpoint is closed again.
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void profileUpdateAppliesAndOnlyToTheCaller() throws Exception {
        Session caller = register("priya", "Priya Raghavan", "priya@example.com");
        register("other", "Other Person", "other@example.com");

        mvc.perform(put("/api/v1/users/me")
                        .session(caller.session())
                        .cookie(caller.csrfCookie())
                        .header("X-XSRF-TOKEN", caller.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"displayName":"Priya R.","username":"priya_r",
                                 "bio":"Backend engineer","avatarUrl":"https://example.com/p.png"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Priya R."))
                .andExpect(jsonPath("$.username").value("priya_r"))
                .andExpect(jsonPath("$.bio").value("Backend engineer"))
                .andExpect(jsonPath("$.avatarUrl").value("https://example.com/p.png"))
                .andExpect(jsonPath("$.email").value("priya@example.com"));

        // Username changes are unique across accounts.
        mvc.perform(put("/api/v1/users/me")
                        .session(caller.session())
                        .cookie(caller.csrfCookie())
                        .header("X-XSRF-TOKEN", caller.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"other\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errors[0].field").value("username"));

        // The other account is untouched.
        assertThat(jdbcTemplate.queryForObject(
                "select display_name from users where username = 'other'", String.class))
                .isEqualTo("Other Person");
    }

    @Test
    void searchReturnsRealAccountsAndExcludesTheCaller() throws Exception {
        Session caller = register("searchbot", "Search Bot", "searchbot@example.com");
        register("search_maya", "Maya Search", "maya2@example.com");
        register("search_mayhem", "Mayhem Search", "mayhem@example.com");

        mvc.perform(get("/api/v1/users/search")
                        .session(caller.session())
                        .param("q", "search_"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].username").exists())
                .andExpect(jsonPath("$[0].email").doesNotExist());

        mvc.perform(get("/api/users/search")
                        .session(caller.session())
                        .param("q", "searchbot"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // ------------------------------------------------------------------ helpers

    private record Session(MockHttpSession session, Cookie csrfCookie, String csrfToken) {
    }

    private Browser newBrowser() throws Exception {
        MvcResult result = mvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).as("XSRF-TOKEN cookie must be set eagerly").isNotNull();
        assertThat(cookie.getValue()).isEqualTo(body.get("token").asText());

        return new Browser(new MockHttpSession(), cookie, body.get("token").asText());
    }

    private Session register(String username, String displayName, String email) throws Exception {
        Browser browser = newBrowser();
        MvcResult result = mvc.perform(post("/api/v1/auth/register")
                        .session(browser.session())
                        .cookie(browser.csrfCookie())
                        .header("X-XSRF-TOKEN", browser.csrfToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(username, displayName, email, "S3cure!pass")))
                .andExpect(status().isCreated())
                .andReturn();

        return new Session((MockHttpSession) result.getRequest().getSession(false),
                browser.csrfCookie(), browser.csrfToken());
    }

    private String registerJson(String username, String displayName, String email, String password) {
        return write(Map.of(
                "username", username,
                "displayName", displayName,
                "email", email,
                "password", password));
    }

    private String loginJson(String identifier, String password) {
        return write(Map.of("identifier", identifier, "password", password));
    }

    private String write(Map<String, String> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
