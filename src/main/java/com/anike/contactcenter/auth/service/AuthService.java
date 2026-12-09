package com.anike.contactcenter.auth.service;

import com.anike.contactcenter.auth.api.LoginRequest;
import com.anike.contactcenter.auth.api.RegisterRequest;
import com.anike.contactcenter.auth.api.UserResponse;
import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.domain.User;
import com.anike.contactcenter.auth.repository.UserRepository;
import com.anike.contactcenter.auth.security.JwtTokenService;
import com.anike.contactcenter.auth.security.JwtTokenService.IssuedToken;
import com.anike.contactcenter.auth.security.RefreshTokenService;
import com.anike.contactcenter.auth.security.RefreshTokenService.RotatedRefreshToken;
import com.anike.contactcenter.common.error.InvalidCredentialsException;
import com.anike.contactcenter.common.error.InvalidRefreshTokenException;
import com.anike.contactcenter.common.error.NotFoundException;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AccountProvisioningService accountProvisioningService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;

    public AuthService(
            AccountProvisioningService accountProvisioningService,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            RefreshTokenService refreshTokenService) {
        this.accountProvisioningService = accountProvisioningService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthResult register(RegisterRequest request) {
        AccountProvisioningService.ProvisionedAccount account =
                accountProvisioningService.createUser(
                        request.email(), request.password(), Role.CUSTOMER, request.displayName());
        return issueTokens(account.id(), account.email(), account.role());
    }

    @Transactional
    public AuthResult login(LoginRequest request) {
        User user = userRepository.findByEmail(User.normalizeEmail(request.email()))
                .orElseThrow(InvalidCredentialsException::new);
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        return issueTokens(user.getId(), user.getEmail(), user.getRole());
    }

    /**
     * Not transactional on purpose. The rotation transaction must be able to commit
     * a family revocation and still surface its exception to the caller.
     */
    public AuthResult refresh(String rawRefreshToken) {
        RotatedRefreshToken rotated = refreshTokenService.rotate(rawRefreshToken);
        User user = userRepository.findById(rotated.userId())
                .orElseThrow(() -> new InvalidRefreshTokenException("The account for this session no longer exists"));
        IssuedToken accessToken = jwtTokenService.issue(user.getId(), user.getEmail(), user.getRole());
        return new AuthResult(accessToken.value(), accessToken.expiresInSeconds(), rotated.value());
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Account not found"));
        return UserResponse.from(user);
    }

    public void logout(String rawRefreshToken) {
        refreshTokenService.revoke(rawRefreshToken);
    }

    private AuthResult issueTokens(UUID userId, String email, Role role) {
        IssuedToken accessToken = jwtTokenService.issue(userId, email, role);
        String refreshToken = refreshTokenService.issue(userId);
        return new AuthResult(accessToken.value(), accessToken.expiresInSeconds(), refreshToken);
    }
}
