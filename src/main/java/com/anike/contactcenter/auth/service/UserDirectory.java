package com.anike.contactcenter.auth.service;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Read-only view of accounts for other modules. Supervisors need a name to render next
 * to an agent, and no other module may query the user table directly.
 */
public interface UserDirectory {

    /**
     * @return one entry per id that exists; unknown ids are simply absent
     */
    Map<UUID, UserSummary> summaries(Collection<UUID> userIds);

    record UserSummary(UUID id, String email, String displayName) {
    }
}
