package com.anike.contactcenter.supervisor;

import com.anike.contactcenter.supervisor.api.SupervisorOverview;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Pushes the same snapshot the REST endpoint returns. A periodic rebuild is deliberate:
 * it reflects clock-driven wait times without a timer per chat, and the query is a single
 * indexed read of two small tables.
 *
 * <p>The interval is configurable so tests can speed it up. A failure here must not kill
 * the shared scheduler, hence the catch.
 */
@Component
public class SupervisorOverviewBroadcaster {

    static final String DESTINATION = "/topic/supervisor/overview";
    private static final Logger log = LoggerFactory.getLogger(SupervisorOverviewBroadcaster.class);

    private final SupervisorOverviewService overviewService;
    private final SimpMessagingTemplate messagingTemplate;

    public SupervisorOverviewBroadcaster(
            SupervisorOverviewService overviewService, SimpMessagingTemplate messagingTemplate) {
        this.overviewService = overviewService;
        this.messagingTemplate = messagingTemplate;
    }

    @Scheduled(fixedDelayString = "${app.supervisor.refresh-interval-ms:2000}")
    public void broadcast() {
        try {
            SupervisorOverview overview = overviewService.overview();
            messagingTemplate.convertAndSend(DESTINATION, overview);
        } catch (RuntimeException exception) {
            log.warn("Could not broadcast the supervisor overview", exception);
        }
    }
}
