package com.nexusflow.common.error;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Centralized error translation. Every error surfaced to clients is an
 * RFC 7807 problem+json document with: type, title, status, detail, instance,
 * plus NexusFlow extensions: code, tenantId, traceId, timestamp.
 * Stack traces and internal messages are never leaked to the client.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> apiException(ApiException ex, HttpServletRequest req) {
        return problem(ex.status(), ex.code().code(), ex.getMessage(), req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        var violations = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> "%s: %s".formatted(f.getField(), f.getDefaultMessage()))
                .toList();
        return problem(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED.code(),
                "Request validation failed: " + String.join("; ", violations), req);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> malformed(Exception ex, HttpServletRequest req) {
        return problem(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_FAILED.code(),
                "Malformed request", req);
    }

    @ExceptionHandler(org.springframework.dao.OptimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> optimisticLock(HttpServletRequest req) {
        return problem(HttpStatus.CONFLICT, ErrorCode.CONFLICT.code(),
                "Resource was modified concurrently; reload and retry", req);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> internal(Exception ex, HttpServletRequest req) {
        // Structured server-side log; client only gets an opaque 500.
        log.error("Unhandled exception tenant={} path={}", TenantContext.tenantId(), req.getRequestURI(), ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR.code(),
                "An internal error occurred", req);
    }

    private ResponseEntity<Map<String, Object>> problem(HttpStatus status, String code, String detail,
                                                         HttpServletRequest req) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", URI.create("https://docs.nexusflow.io/errors/" + code));
        body.put("title", status.getReasonPhrase());
        body.put("status", status.value());
        body.put("detail", detail);
        body.put("instance", req.getRequestURI());
        body.put("code", code);
        body.put("tenantId", TenantContext.tenantId());
        body.put("traceId", TenantContext.traceId());
        body.put("timestamp", Instant.now().toString());
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }
}
