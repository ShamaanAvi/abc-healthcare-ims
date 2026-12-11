/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : GlobalExceptionHandler.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Turns every exception thrown by a controller into the
 *               standard ApiError JSON with the right HTTP status. Shared by
 *               all servlet services through auto-configuration. A 403 from
 *               a role check is also recorded as a DENIED audit event (R05).
 *  Design ref : TRD Section 11 (error model), Section 7.10 (audit)
 *  Traces to  : NFR-Q2, C-7, FR4, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.MismatchedInputException;
import uk.ac.kingston.ims.common.audit.AccessAuditor;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Central exception-to-response mapping (selection on exception type):
 * <ul>
 *   <li>{@link ValidationException}, bean validation, malformed input: 400</li>
 *   <li>{@link UnauthorizedException}, {@link AuthenticationException}: 401</li>
 *   <li>{@link ForbiddenException}, {@link AccessDeniedException}: 403</li>
 *   <li>{@link NotFoundException}: 404</li>
 *   <li>{@link ConflictException}: 409</li>
 *   <li>{@link DownstreamServiceException}: 502</li>
 *   <li>anything else: 500 with a generic message (no stack trace in the body)</li>
 * </ul>
 * Standard Spring MVC exceptions are handled by the parent class and
 * reshaped into {@link ApiError} in {@link #handleExceptionInternal}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** Records refusals by role; {@code null} in a service without auditing. */
    private final AccessAuditor accessAuditor;

    /** Handler without auditing of role refusals. */
    public GlobalExceptionHandler() {
        this(null);
    }

    /**
     * @param accessAuditor records refusals by role, or {@code null} for none
     */
    public GlobalExceptionHandler(AccessAuditor accessAuditor) {
        this.accessAuditor = accessAuditor;
    }

    /**
     * Maps IMS business exceptions to their HTTP status.
     *
     * @param exception the business exception
     * @param request   current request
     * @return the error response
     */
    @ExceptionHandler(ImsException.class)
    public ResponseEntity<ApiError> handleImsException(ImsException exception, HttpServletRequest request) {
        HttpStatus status = switch (exception) {
            case UnauthorizedException ignored -> HttpStatus.UNAUTHORIZED;
            case NotFoundException ignored -> HttpStatus.NOT_FOUND;
            case ConflictException ignored -> HttpStatus.CONFLICT;
            case ForbiddenException ignored -> HttpStatus.FORBIDDEN;
            case ValidationException ignored -> HttpStatus.BAD_REQUEST;
            case DownstreamServiceException ignored -> HttpStatus.BAD_GATEWAY;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        if (status.is5xxServerError()) {
            log.warn("Request failed status={} path={} reason={}", status.value(),
                    request.getRequestURI(), exception.getMessage(), exception.getCause());
        }
        return build(status, exception.getMessage(), request.getRequestURI(), Map.of());
    }

    /**
     * Role check failed, e.g. {@code @PreAuthorize} denied the call.
     *
     * @param exception the access-denied exception
     * @param request   current request
     * @return 403 error response
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception,
                                                       HttpServletRequest request) {
        auditRoleRefusal(request);
        return build(HttpStatus.FORBIDDEN, "You do not have permission to perform this action",
                request.getRequestURI(), Map.of());
    }

    /**
     * Records a refusal by role. Nothing is served either way, so a failure to store the
     * record is logged and the caller still gets the 403.
     */
    private void auditRoleRefusal(HttpServletRequest request) {
        if (accessAuditor == null) {
            return;
        }
        try {
            accessAuditor.denied(AccessAuditor.ENDPOINT_RESOURCE_TYPE,
                    request.getMethod() + " " + request.getRequestURI(), null); // Traces: FR4, FR15
        } catch (RuntimeException auditFailure) {
            log.error("Role refusal could not be audited path={}", request.getRequestURI(), auditFailure);
        }
    }

    /**
     * Caller is not authenticated.
     *
     * @param exception the authentication exception
     * @param request   current request
     * @return 401 error response
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException exception,
                                                         HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, "Authentication is required", request.getRequestURI(), Map.of());
    }

    /**
     * Last resort: logs the full exception, returns a generic 500.
     *
     * @param exception the unexpected exception
     * @param request   current request
     * @return 500 error response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception, HttpServletRequest request) {
        log.error("Unexpected error path={}", request.getRequestURI(), exception);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred",
                request.getRequestURI(), Map.of());
    }

    /**
     * Bean validation failed on a request body: 400 with one message per field.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(fieldError ->
                fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage()));
        ApiError body = build(HttpStatus.BAD_REQUEST, "Validation failed", pathOf(request), fieldErrors).getBody();
        return ResponseEntity.badRequest().headers(headers).body(body);
    }

    /**
     * A path variable or query parameter has the wrong type (for example
     * {@code /api/patients/abc} or {@code ?type=NURSE}): 400 naming the
     * parameter and what it must be. The rejected value is not echoed.
     */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException exception, HttpHeaders headers,
                                                        HttpStatusCode status, WebRequest request) {
        String name = exception instanceof MethodArgumentTypeMismatchException mismatch
                ? mismatch.getName()
                : exception.getPropertyName();
        String expectation = describeType(exception.getRequiredType());
        ApiError body = build(HttpStatus.BAD_REQUEST, "Parameter '" + name + "' must be " + expectation,
                pathOf(request), Map.of(name, "must be " + expectation)).getBody();
        return ResponseEntity.badRequest().headers(headers).body(body);
    }

    /**
     * The request body is not valid JSON, or a field has the wrong type or
     * an unknown enum value: 400 naming the field when Jackson knows it.
     */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        String message = "Request body is not valid JSON";
        Map<String, String> fieldErrors = Map.of();
        if (findCause(exception, JacksonException.class) instanceof JacksonException jackson
                && !jackson.getPath().isEmpty()) {
            String field = fieldPath(jackson.getPath());
            Class<?> targetType = jackson instanceof MismatchedInputException mismatched
                    ? mismatched.getTargetType()
                    : null;
            String expectation = targetType != null ? "must be " + describeType(targetType) : "has an invalid value";
            message = "Request body field '" + field + "' " + expectation;
            fieldErrors = Map.of(field, expectation);
        }
        ApiError body = build(HttpStatus.BAD_REQUEST, message, pathOf(request), fieldErrors).getBody();
        return ResponseEntity.badRequest().headers(headers).body(body);
    }

    /**
     * Constraint annotations on controller parameters failed (for example
     * {@code @Min(0) int page}): 400 with one message per parameter.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getParameterValidationResults().forEach(result -> {
            String name = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().stream().findFirst().ifPresent(error ->
                    fieldErrors.putIfAbsent(name == null ? "parameter" : name, error.getDefaultMessage()));
        });
        String message = fieldErrors.isEmpty()
                ? "Validation failed"
                : "Invalid parameter: " + fieldErrors.entrySet().stream()
                        .map(entry -> entry.getKey() + " " + entry.getValue())
                        .reduce((left, right) -> left + "; " + right).orElse("");
        ApiError body = build(HttpStatus.BAD_REQUEST, message, pathOf(request), fieldErrors).getBody();
        return ResponseEntity.badRequest().headers(headers).body(body);
    }

    /**
     * No controller matches the path inside a routed service: 404 that names
     * the method and path instead of Spring's "No static resource" text.
     */
    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException exception,
                                                                    HttpHeaders headers, HttpStatusCode status,
                                                                    WebRequest request) {
        String method = request instanceof ServletWebRequest servletRequest
                ? servletRequest.getRequest().getMethod()
                : exception.getHttpMethod().name();
        ApiError body = build(HttpStatus.NOT_FOUND, "No endpoint " + method + " " + pathOf(request),
                pathOf(request), Map.of()).getBody();
        return ResponseEntity.status(HttpStatus.NOT_FOUND).headers(headers).body(body);
    }

    /**
     * Reshapes every other standard Spring MVC exception (wrong method,
     * unsupported media type, missing parameter...) into an {@link ApiError}.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
                                                             HttpHeaders headers, HttpStatusCode statusCode,
                                                             WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        String reason = status != null ? status.getReasonPhrase() : "Error";
        String message = reason;
        if (exception instanceof ErrorResponse errorResponse && errorResponse.getBody().getDetail() != null) {
            message = errorResponse.getBody().getDetail();
        }
        ApiError apiError = new ApiError(Instant.now(), statusCode.value(), reason, message,
                pathOf(request), MDC.get(CorrelationId.MDC_KEY), Map.of());
        return ResponseEntity.status(statusCode).headers(headers).body(apiError);
    }

    private ResponseEntity<ApiError> build(HttpStatus status, String message, String path,
                                           Map<String, String> fieldErrors) {
        ApiError apiError = new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), message,
                path, MDC.get(CorrelationId.MDC_KEY), fieldErrors);
        return ResponseEntity.status(status).body(apiError);
    }

    /**
     * Describes what a parameter or field must be, in words a client can act on.
     *
     * @param type the expected Java type, may be {@code null}
     * @return for example "a whole number", "a UUID" or "one of [DOCTOR, RADIOLOGIST]"
     */
    static String describeType(Class<?> type) {
        if (type == null) {
            return "a valid value";
        }
        if (type.isEnum()) {
            return "one of " + Arrays.toString(type.getEnumConstants());
        }
        if (type == Long.class || type == long.class || type == Integer.class || type == int.class) {
            return "a whole number";
        }
        if (type == UUID.class) {
            return "a UUID";
        }
        if (type == LocalDate.class) {
            return "a date (yyyy-mm-dd)";
        }
        if (type == Instant.class) {
            return "an ISO-8601 date-time";
        }
        if (type == BigDecimal.class || type == Double.class || type == double.class) {
            return "a number";
        }
        if (type == Boolean.class || type == boolean.class) {
            return "true or false";
        }
        return "of type " + type.getSimpleName();
    }

    private static String fieldPath(List<JacksonException.Reference> path) {
        StringBuilder field = new StringBuilder();
        for (JacksonException.Reference reference : path) {
            if (reference.getPropertyName() != null) {
                field.append(field.isEmpty() ? "" : ".").append(reference.getPropertyName());
            } else if (reference.getIndex() >= 0) {
                field.append('[').append(reference.getIndex()).append(']');
            }
        }
        return field.isEmpty() ? "body" : field.toString();
    }

    private static Throwable findCause(Throwable throwable, Class<? extends Throwable> type) {
        Throwable current = throwable;
        while (current != null && !type.isInstance(current)) {
            current = current.getCause() == current ? null : current.getCause();
        }
        return current;
    }

    private static String pathOf(WebRequest request) {
        return request instanceof ServletWebRequest servletRequest
                ? servletRequest.getRequest().getRequestURI()
                : null;
    }
}
