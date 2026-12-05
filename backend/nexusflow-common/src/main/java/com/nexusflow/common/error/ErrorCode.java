package com.nexusflow.common.error;

/**
 * Stable, machine-readable error codes returned in RFC 7807 problem details
 * ({@code code} extension field). Codes are append-only: never reuse or rename.
 */
public enum ErrorCode {
    VALIDATION_FAILED("VALIDATION_FAILED"),
    UNAUTHENTICATED("UNAUTHENTICATED"),
    ACCESS_DENIED("ACCESS_DENIED"),
    TENANT_REQUIRED("TENANT_REQUIRED"),
    TENANT_MISMATCH("TENANT_MISMATCH"),
    RESOURCE_NOT_FOUND("RESOURCE_NOT_FOUND"),
    CONFLICT("CONFLICT"),
    IDEMPOTENCY_REPLAY("IDEMPOTENCY_REPLAY"),
    RATE_LIMITED("RATE_LIMITED"),
    UPSTREAM_TIMEOUT("UPSTREAM_TIMEOUT"),
    INTERNAL_ERROR("INTERNAL_ERROR");

    private final String code;

    ErrorCode(String code) { this.code = code; }

    public String code() { return code; }
}
