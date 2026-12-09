package com.anike.contactcenter.routing.domain;

/**
 * WAITING -> ASSIGNED -> ACTIVE -> CLOSED, with ASSIGNED -> WAITING when an agent does
 * not accept before the assignment timeout.
 */
public enum ChatStatus {
    WAITING,
    ASSIGNED,
    ACTIVE,
    CLOSED
}
