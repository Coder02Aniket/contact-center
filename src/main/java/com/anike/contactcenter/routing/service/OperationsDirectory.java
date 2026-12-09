package com.anike.contactcenter.routing.service;

/**
 * The read side of routing that the supervisor feed needs: what is waiting, and who is
 * on shift. It returns timestamps rather than computed durations so the presentation
 * layer owns the clock and the module boundary stays free of formatting concerns.
 */
public interface OperationsDirectory {

    OperationsSnapshot snapshot();
}
