package com.anike.contactcenter.auth.bootstrap;

import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.domain.User;
import com.anike.contactcenter.auth.repository.UserRepository;
import com.anike.contactcenter.auth.service.AccountProvisioningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the first supervisor when the environment provides credentials. Migrations
 * cannot read environment variables, and a hardcoded hash in a migration would be a
 * committed credential, so bootstrap is the honest option.
 *
 * Both values are required; with either missing the runner does nothing. The password
 * is never logged.
 */
@Component
public class SupervisorBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SupervisorBootstrapRunner.class);

    private final UserRepository userRepository;
    private final AccountProvisioningService accountProvisioningService;
    private final String email;
    private final String password;

    public SupervisorBootstrapRunner(
            UserRepository userRepository,
            AccountProvisioningService accountProvisioningService,
            @Value("${app.bootstrap.supervisor.email:}") String email,
            @Value("${app.bootstrap.supervisor.password:}") String password) {
        this.userRepository = userRepository;
        this.accountProvisioningService = accountProvisioningService;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.info("Supervisor bootstrap skipped: app.bootstrap.supervisor.email and password are not both set");
            return;
        }
        String normalizedEmail = User.normalizeEmail(email);
        if (userRepository.existsByEmail(normalizedEmail)) {
            log.info("Supervisor bootstrap skipped: {} already exists", normalizedEmail);
            return;
        }
        accountProvisioningService.createUser(normalizedEmail, password, Role.SUPERVISOR, null);
        log.info("Supervisor bootstrap created account {}", normalizedEmail);
    }
}
