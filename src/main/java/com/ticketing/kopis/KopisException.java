package com.ticketing.kopis;

public class KopisException extends RuntimeException {

    public KopisException(String message) {
        super(message);
    }

    public KopisException(String message, Throwable cause) {
        super(message, cause);
    }
}
