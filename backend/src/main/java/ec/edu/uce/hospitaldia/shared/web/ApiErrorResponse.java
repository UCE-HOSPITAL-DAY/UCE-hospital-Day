package ec.edu.uce.hospitaldia.shared.web;

/**
 * Error body returned by every REST endpoint. It matches the shared frontend model ApiError
 * (packages/shared/src/models/api-error.ts).
 */
public record ApiErrorResponse(int status, String code, String message, String timestamp, String path) {}