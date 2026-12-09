package com.anike.contactcenter.auth.service;

import com.anike.contactcenter.auth.domain.Role;
import java.util.UUID;

/**
 * The only way another module may create an account. Routing provisions agent
 * profiles through this interface instead of touching the user repository.
 */
public interface AccountProvisioningService {

    /**
     * @param displayName optional; when null or blank it is derived from the email
     *                    local part so every account always has a display name
     */
    ProvisionedAccount createUser(String email, String rawPassword, Role role, String displayName);

    record ProvisionedAccount(UUID id, String email, String displayName, Role role) {
    }
}
