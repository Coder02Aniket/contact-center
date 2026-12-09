package com.anike.contactcenter.presence;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Runs once before the application starts accepting traffic. No WebSocket session can
 * exist yet, so every agent is OFFLINE and every chat left ASSIGNED or ACTIVE belongs to
 * a previous process. Requeuing them is the only way a crash does not strand a customer
 * with an agent who no longer exists.
 *
 * <p>This is a single-instance assumption. A multi-instance deployment would need to
 * reconcile only the agents whose Redis session keys are gone and would need a leader for
 * the sweep.
 */
@Component
public class PresenceStartupReconciler implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PresenceStartupReconciler.class);

    private final PresenceService presenceService;

    public PresenceStartupReconciler(PresenceService presenceService) {
        this.presenceService = presenceService;
    }

    @Override
    public void run(ApplicationArguments args) {
        presenceService.reconcileAfterRestart();
        log.info("Presence reconciled: every agent starts OFFLINE");
    }
}
