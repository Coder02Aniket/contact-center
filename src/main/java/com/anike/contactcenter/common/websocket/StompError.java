package com.anike.contactcenter.common.websocket;

import java.time.Instant;

/**
 * Failure shape for STOMP requests. The REST API answers with {@code ApiError}; messages
 * arrive out of band on a user queue, so they carry the same code/vocabulary without
 * pretending to be an HTTP response.
 */
public record StompError(Instant timestamp, String code, String message, String destination) {

    public static StompError of(String code, String message, String destination) {
        return new StompError(Instant.now(), code, message, destination);
    }
}
