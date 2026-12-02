package com.chatsphere.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.StringUtils;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Every error is application/problem+json with traceId and no stack traces. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String PROBLEM_TYPE_BASE = "https://chatsphere.dev/problems/";
    private static final String TRACE_ID = "traceId";

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApiException(ApiException ex, HttpServletRequest request) {
        ProblemDetail problem = problem(ex.status(), ex.problemType(), ex.title(),
                ex.getMessage(), request.getRequestURI());

        if (ex instanceof ConflictException conflict && conflict.field() != null) {
            problem.setProperty("errors", List.of(Map.of(
                    "field", conflict.field(),
                    "message", ex.getMessage())));
        }

        return response(problem);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex,
                                                            HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "validation-failed",
                "Validation failed", "One or more fields are invalid.", request.getRequestURI());
        List<Map<String, String>> errors = ex.getConstraintViolations().stream()
                .map(violation -> Map.of(
                        "field", violation.getPropertyPath().toString(),
                        "message", violation.getMessage()))
                .toList();
        problem.setProperty("errors", errors);
        return response(problem);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Object> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                     HttpServletRequest request) {
        String detail = ex.getName() == null
                ? "A request parameter has an invalid value."
                : "Parameter '" + ex.getName() + "' has an invalid value.";
        return response(problem(HttpStatus.BAD_REQUEST, "validation-failed",
                "Validation failed", detail, request.getRequestURI()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleDataIntegrityViolation(DataIntegrityViolationException ex,
                                                               HttpServletRequest request) {
        log.warn("[{}] Data integrity violation: {}", currentTraceId(), ex.getMessage());
        return response(problem(HttpStatus.CONFLICT, "conflict", "Conflict",
                "The request conflicts with existing data.", request.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleIllegalArgument(IllegalArgumentException ex,
                                                        HttpServletRequest request) {
        String detail = StringUtils.hasText(ex.getMessage())
                ? ex.getMessage() : "Invalid request parameter.";
        return response(problem(HttpStatus.BAD_REQUEST, "validation-failed",
                "Validation failed", detail, request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("[{}] Unhandled exception", currentTraceId(), ex);
        return response(problem(HttpStatus.INTERNAL_SERVER_ERROR, "internal-error",
                "Internal server error", "An unexpected error occurred.", request.getRequestURI()));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "validation-failed",
                "Validation failed", "One or more fields are invalid.", requestUri(request));
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(this::fieldError)
                .toList();
        problem.setProperty("errors", errors);
        return response(problem);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        return response(problem(HttpStatus.BAD_REQUEST, "validation-failed",
                "Validation failed", "Malformed or unreadable request body.", requestUri(request)));
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        return response(problem(HttpStatus.NOT_FOUND, "not-found", "Resource not found",
                "The requested resource does not exist.", requestUri(request)));
    }

    /** Spring MVC's built-in handlers also get problem+json, traceId and a type URI. */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
                                                          HttpStatusCode statusCode,
                                                          WebRequest request) {
        HttpHeaders problemHeaders = new HttpHeaders();
        problemHeaders.putAll(headers);
        if (body instanceof ProblemDetail problem) {
            problemHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
            if (problem.getProperties().get(TRACE_ID) == null) {
                problem.setProperty(TRACE_ID, currentTraceId());
            }
            if (problem.getInstance() == null) {
                problem.setInstance(URI.create(requestUri(request)));
            }
            if (problem.getType() == null || URI.create("about:blank").equals(problem.getType())) {
                problem.setType(URI.create(PROBLEM_TYPE_BASE + typeSuffix(statusCode)));
            }
        }
        return super.createResponseEntity(body, problemHeaders, statusCode, request);
    }

    private Map<String, String> fieldError(FieldError error) {
        return Map.of("field", error.getField(), "message", error.getDefaultMessage() == null
                ? "invalid value" : error.getDefaultMessage());
    }

    private ProblemDetail problem(HttpStatus status, String type, String title, String detail,
                                  String instance) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create(PROBLEM_TYPE_BASE + type));
        problem.setInstance(URI.create(instance));
        problem.setProperty(TRACE_ID, currentTraceId());
        return problem;
    }

    private ResponseEntity<Object> response(ProblemDetail problem) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return new ResponseEntity<>(problem, headers, problem.getStatus());
    }

    private String currentTraceId() {
        String traceId = MDC.get(TRACE_ID);
        return StringUtils.hasText(traceId) ? traceId : UUID.randomUUID().toString().replace("-", "");
    }

    private String requestUri(WebRequest request) {
        String description = request.getDescription(false);
        return description.startsWith("uri=") ? description.substring(4) : description;
    }

    private String typeSuffix(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "validation-failed";
            case 401 -> "unauthenticated";
            case 403 -> "forbidden";
            case 404 -> "not-found";
            case 409 -> "conflict";
            case 422 -> "business-rule-violation";
            case 429 -> "rate-limited";
            default -> "internal-error";
        };
    }
}
