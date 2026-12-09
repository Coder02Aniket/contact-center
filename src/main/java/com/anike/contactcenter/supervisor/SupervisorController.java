package com.anike.contactcenter.supervisor;

import com.anike.contactcenter.supervisor.api.SupervisorOverview;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/supervisor")
public class SupervisorController {

    private final SupervisorOverviewService overviewService;

    public SupervisorController(SupervisorOverviewService overviewService) {
        this.overviewService = overviewService;
    }

    /**
     * The initial paint. The STOMP feed on /topic/supervisor/overview keeps it current
     * afterwards, and the two share the same record so the client parses one shape.
     */
    @GetMapping("/overview")
    @PreAuthorize("hasRole('SUPERVISOR')")
    public SupervisorOverview overview() {
        return overviewService.overview();
    }
}
