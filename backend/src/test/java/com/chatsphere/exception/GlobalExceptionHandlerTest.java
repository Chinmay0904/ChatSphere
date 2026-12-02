package com.chatsphere.exception;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chatsphere.common.RequestIdFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private static final String PROBLEM_TYPE_BASE = "https://chatsphere.dev/problems/";

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .addFilters(new RequestIdFilter())
                .build();
    }

    @Test
    void apiExceptionBecomesProblemDetailWithTraceId() throws Exception {
        mockMvc.perform(get("/api/v1/users/missing").header(RequestIdFilter.HEADER_NAME, "req-123"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(header().string(RequestIdFilter.HEADER_NAME, "req-123"))
                .andExpect(jsonPath("$.type").value(PROBLEM_TYPE_BASE + "not-found"))
                .andExpect(jsonPath("$.title").value("Resource not found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("User 'missing' does not exist."))
                .andExpect(jsonPath("$.instance").value("/api/v1/users/missing"))
                .andExpect(jsonPath("$.traceId").value("req-123"))
                .andExpect(jsonPath("$.stackTrace").doesNotExist());
    }

    @Test
    void validationFailureExposesFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value(PROBLEM_TYPE_BASE + "validation-failed"))
                .andExpect(jsonPath("$.detail").value("One or more fields are invalid."))
                .andExpect(jsonPath("$.errors[0].field").value("email"))
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void illegalArgumentBecomesBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/illegal"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value(PROBLEM_TYPE_BASE + "validation-failed"))
                .andExpect(jsonPath("$.detail").value("bad id"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @Test
    void unexpectedFailureHidesInternalMessageAndStackTrace() throws Exception {
        mockMvc.perform(get("/api/v1/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.type").value(PROBLEM_TYPE_BASE + "internal-error"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("sensitive internal detail"))))
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    @RestController
    static class ThrowingController {

        @GetMapping("/api/v1/users/missing")
        String missing() {
            throw NotFoundException.forResource("User", "missing");
        }

        @PostMapping("/api/v1/validate")
        String validate(@Valid @RequestBody Payload payload) {
            return payload.email();
        }

        @GetMapping("/api/v1/illegal")
        String illegal() {
            throw new IllegalArgumentException("bad id");
        }

        @GetMapping("/api/v1/boom")
        String boom() {
            throw new IllegalStateException("sensitive internal detail");
        }
    }

    record Payload(@NotBlank String email) {
    }
}
