package com.nexusflow.common.error;

import org.springframework.http.HttpStatus;

/**
 * Domain-level exception carrying an HTTP status and a stable {@link ErrorCode}.
 * Controllers never build error payloads; this exception family is translated
 * centrally by {@link GlobalExceptionHandler}.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final ErrorCode code;

    public ApiException(HttpStatus status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public ApiException(HttpStatus status, ErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.code = code;
    }

    /** 404 for a missing domain resource, e.g. asset or incident lookup. */
    public static ApiException notFound(String what, Object id) {
        return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.RESOURCE_NOT_FOUND,
                "%s '%s' not found".formatted(what, id));
    }

    /** 409 on optimistic-locking or business-rule conflicts. */
    public static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, ErrorCode.CONFLICT, message);
    }

    /** 403 when the principal may not access the tenant/org scope. */
    public static ApiException tenantMismatch() {
        return new ApiException(HttpStatus.FORBIDDEN, ErrorCode.TENANT_MISMATCH,
                "Requested tenant does not match the authenticated principal");
    }

    public HttpStatus status() { return status; }
    public ErrorCode code() { return code; }
}
