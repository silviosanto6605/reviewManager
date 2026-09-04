package com.silviosanto.reviewManager.exception;

import java.time.LocalDateTime;
import java.util.Map;

public record ErrorResponse(
        int status,
        String message,
        LocalDateTime timestamp,
        Map<String, String> errors) {

    public ErrorResponse(int status, String msg, LocalDateTime timestamp) {
       this(status, msg, timestamp, null);
    }
}
