package com.anike.contactcenter.supervisor;

import com.anike.contactcenter.auth.service.UserDirectory;
import com.anike.contactcenter.auth.service.UserDirectory.UserSummary;
import com.anike.contactcenter.routing.domain.AgentStatus;
import com.anike.contactcenter.routing.service.OperationsDirectory;
import com.anike.contactcenter.routing.service.OperationsSnapshot;
import com.anike.contactcenter.supervisor.api.AgentView;
import com.anike.contactcenter.supervisor.api.SupervisorOverview;
import com.anike.contactcenter.supervisor.api.WaitingChatView;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Joins the routing snapshot to account names. Time comes from the injected clock so the
 * wait values are testable and consistent with the accept timeout.
 */
@Service
public class SupervisorOverviewService {

    private final OperationsDirectory operationsDirectory;
    private final UserDirectory userDirectory;
    private final Clock clock;

    public SupervisorOverviewService(
            OperationsDirectory operationsDirectory, UserDirectory userDirectory, Clock clock) {
        this.operationsDirectory = operationsDirectory;
        this.userDirectory = userDirectory;
        this.clock = clock;
    }

    public SupervisorOverview overview() {
        Instant now = clock.instant();
        OperationsSnapshot snapshot = operationsDirectory.snapshot();

        List<WaitingChatView> waiting = snapshot.waiting().stream()
                .map(chat -> new WaitingChatView(
                        chat.chatId(), chat.requiredSkill(), chat.priority(), secondsSince(chat.createdAt(), now)))
                .toList();

        Map<UUID, UserSummary> profiles = userDirectory.summaries(
                snapshot.agents().stream().map(OperationsSnapshot.AgentRosterEntry::userId).toList());

        List<AgentView> agents = snapshot.agents().stream()
                .map(agent -> {
                    UserSummary profile = profiles.get(agent.userId());
                    return new AgentView(
                            agent.agentId(),
                            agent.userId(),
                            profile == null ? "Unknown agent" : profile.displayName(),
                            profile == null ? null : profile.email(),
                            agent.status(),
                            agent.capacity(),
                            agent.activeChats(),
                            agent.skills());
                })
                .sorted(Comparator.comparing(AgentView::displayName, String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new SupervisorOverview(
                now,
                waiting.size(),
                waiting.stream().mapToLong(WaitingChatView::waitSeconds).max().orElse(0),
                count(agents, AgentStatus.AVAILABLE),
                count(agents, AgentStatus.BUSY),
                count(agents, AgentStatus.OFFLINE),
                waiting,
                agents);
    }

    private static int count(List<AgentView> agents, AgentStatus status) {
        return (int) agents.stream().filter(agent -> agent.status() == status).count();
    }

    private static long secondsSince(Instant then, Instant now) {
        return Math.max(0, Duration.between(then, now).toSeconds());
    }
}
