package com.anike.contactcenter.routing.service;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * One timer for the whole application, not a thread per chat. It requeues expired
 * assignments and then drains the queue, because a requeue by definition frees an agent
 * slot and there may be a waiting chat to fill it.
 */
@Component
public class AssignmentTimeoutSweeper {

    private static final Logger log = LoggerFactory.getLogger(AssignmentTimeoutSweeper.class);

    private final AssignmentTimeoutRequeuer requeuer;
    private final AssignmentDispatcher dispatcher;
    private final Clock clock;

    public AssignmentTimeoutSweeper(
            AssignmentTimeoutRequeuer requeuer,
            AssignmentDispatcher dispatcher,
            Clock clock) {
        this.requeuer = requeuer;
        this.dispatcher = dispatcher;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.routing.sweep-interval:5000}")
    public void sweep() {
        int requeued = requeuer.requeueExpired(clock.instant());
        if (requeued > 0) {
            int assigned = dispatcher.drainWaiting();
            log.info("Requeued {} expired assignment(s) and assigned {} waiting chat(s)", requeued, assigned);
        }
    }
}
