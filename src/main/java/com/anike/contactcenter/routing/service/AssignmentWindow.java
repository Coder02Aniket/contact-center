package com.anike.contactcenter.routing.service;

import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The single reader of the assignment timeout. The requeue sweep and the API both need
 * the same window, so it is resolved once here instead of being re-parsed per class.
 */
@Component
public class AssignmentWindow {

    private final Duration timeout;

    public AssignmentWindow(@Value("${app.routing.assignment-timeout:20s}") Duration timeout) {
        if (timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("assignment-timeout must be positive");
        }
        this.timeout = timeout;
    }

    public Duration timeout() {
        return timeout;
    }

    /**
     * @return the instant by which an agent must accept, or null when there is no
     *         assignment in progress
     */
    public Instant deadlineFor(Instant assignedAt) {
        return assignedAt == null ? null : assignedAt.plus(timeout);
    }
}
