package tech.kood.marquee.service;

import java.util.List;

public final class ApiException extends RuntimeException {
    private final int statusCode;
    private final List<String> details;

    public ApiException(int statusCode, String message) {
        this(statusCode, message, List.of());
    }

    public ApiException(int statusCode, String message, List<String> details) {
        super(message);
        this.statusCode = statusCode;
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    public int statusCode() { return statusCode; }
    public List<String> details() { return details; }

    public static ApiException badRequest(String message, List<String> details) {
        return new ApiException(400, message, details);
    }

    public static ApiException notFound(String message) {
        return new ApiException(404, message);
    }

    public static ApiException conflict(String message) {
        return new ApiException(409, message);
    }
}
