package com.anike.contactcenter.auth.service;

import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.domain.User;
import com.anike.contactcenter.auth.repository.UserRepository;
import com.anike.contactcenter.common.error.ConflictException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AccountProvisioningServiceImpl implements AccountProvisioningService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    AccountProvisioningServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public ProvisionedAccount createUser(String email, String rawPassword, Role role, String displayName) {
        String normalizedEmail = User.normalizeEmail(email);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }
        User user = User.register(normalizedEmail, passwordEncoder.encode(rawPassword), role, displayName);
        userRepository.save(user);
        return new ProvisionedAccount(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole());
    }
}
