package com.anike.contactcenter.auth.service;

import com.anike.contactcenter.auth.domain.Role;
import java.util.UUID;

/**
 * The only way another module may create an account. Routing provisions agent
 * profiles through this interface instead of touching the user repository.
 */
public interface AccountProvisioningService {

    ProvisionedAccount createUser(String email, String rawPassword, Role role);

    record ProvisionedAccount(UUID id, String email, Role role) {
    }
}
