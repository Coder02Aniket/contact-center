package com.anike.contactcenter.routing.service;

import org.springframework.stereotype.Service;

/**
 * Runs the assignment loop from outside AssignmentService so every iteration goes
 * through the Spring proxy and therefore gets its own short transaction. Calling
 * assignNextWaiting() from inside AssignmentService would bypass the proxy and run the
 * whole drain in one transaction, holding row locks far longer than necessary.
 */
@Service
public class AssignmentDispatcher {

    /**
     * Safety bound. A drain normally stops because nothing is waiting or no agent can
     * take the chat at the head of the queue; this only prevents an unbounded loop if a
     * future bug makes assignNextWaiting() report progress forever.
     */
    private static final int MAX_ASSIGNMENTS_PER_DRAIN = 1_000;

    private final AssignmentService assignmentService;

    public AssignmentDispatcher(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    /**
     * @return how many chats were assigned during this drain
     */
    public int drainWaiting() {
        int assigned = 0;
        while (assigned < MAX_ASSIGNMENTS_PER_DRAIN && assignmentService.assignNextWaiting().isPresent()) {
            assigned++;
        }
        return assigned;
    }
}
