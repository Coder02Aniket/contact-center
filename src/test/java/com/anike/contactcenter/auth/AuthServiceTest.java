package com.anike.contactcenter.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.anike.contactcenter.auth.api.LoginRequest;
import com.anike.contactcenter.auth.api.RegisterRequest;
import com.anike.contactcenter.auth.domain.Role;
import com.anike.contactcenter.auth.domain.User;
import com.anike.contactcenter.auth.repository.UserRepository;
import com.anike.contactcenter.auth.security.JwtTokenService;
import com.anike.contactcenter.auth.security.RefreshTokenService;
import com.anike.contactcenter.auth.service.AccountProvisioningService;
import com.anike.contactcenter.auth.service.AccountProvisioningService.ProvisionedAccount;
import com.anike.contactcenter.auth.service.AuthResult;
import com.anike.contactcenter.auth.service.AuthService;
import com.anike.contactcenter.common.error.InvalidCredentialsException;
import com.anike.contactcenter.common.error.NotFoundException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private AccountProvisioningService accountProvisioningService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerCreatesACustomerAndReturnsBothTokens() {
        UUID userId = UUID.randomUUID();
        when(accountProvisioningService.createUser("new@example.com", "long-enough-pass", Role.CUSTOMER, null))
                .thenReturn(new ProvisionedAccount(userId, "new@example.com", "new", Role.CUSTOMER));
        when(jwtTokenService.issue(userId, "new@example.com", Role.CUSTOMER))
                .thenReturn(new JwtTokenService.IssuedToken("access-token", 900));
        when(refreshTokenService.issue(userId)).thenReturn("refresh-token");

        AuthResult result = authService.register(new RegisterRequest("new@example.com", "long-enough-pass", null));

        assertThat(result.accessToken()).isEqualTo("access-token");
        assertThat(result.refreshToken()).isEqualTo("refresh-token");
        assertThat(result.expiresInSeconds()).isEqualTo(900);
    }

    @Test
    void registerForwardsAnExplicitDisplayName() {
        UUID userId = UUID.randomUUID();
        when(accountProvisioningService.createUser("named@example.com", "long-enough-pass", Role.CUSTOMER, "Ada Lovelace"))
                .thenReturn(new ProvisionedAccount(userId, "named@example.com", "Ada Lovelace", Role.CUSTOMER));
        when(jwtTokenService.issue(userId, "named@example.com", Role.CUSTOMER))
                .thenReturn(new JwtTokenService.IssuedToken("access-token", 900));
        when(refreshTokenService.issue(userId)).thenReturn("refresh-token");

        authService.register(new RegisterRequest("named@example.com", "long-enough-pass", "Ada Lovelace"));

        verify(accountProvisioningService)
                .createUser("named@example.com", "long-enough-pass", Role.CUSTOMER, "Ada Lovelace");
    }

    @Test
    void loginWithUnknownEmailFailsWithoutTouchingThePasswordEncoder() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("Missing@Example.com", "any-password")))
                .isInstanceOf(InvalidCredentialsException.class);

        verifyNoInteractions(passwordEncoder, jwtTokenService, refreshTokenService);
    }

    @Test
    void loginWithWrongPasswordFailsAndIssuesNoTokens() {
        User user = User.register("known@example.com", "$2a$10$hash", Role.AGENT, "Known Agent");
        when(userRepository.findByEmail("known@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("known@example.com", "wrong-password")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(jwtTokenService, never()).issue(any(), anyString(), any());
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void loginWithCorrectPasswordIssuesTokensForTheStoredRole() {
        User user = User.register("agent@example.com", "$2a$10$hash", Role.AGENT, "Agent Smith");
        when(userRepository.findByEmail("agent@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("right-password", user.getPasswordHash())).thenReturn(true);
        when(jwtTokenService.issue(user.getId(), "agent@example.com", Role.AGENT))
                .thenReturn(new JwtTokenService.IssuedToken("agent-access", 900));
        when(refreshTokenService.issue(user.getId())).thenReturn("agent-refresh");

        AuthResult result = authService.login(new LoginRequest("agent@example.com", "right-password"));

        assertThat(result.accessToken()).isEqualTo("agent-access");
        assertThat(result.refreshToken()).isEqualTo("agent-refresh");
    }

    @Test
    void currentUserFailsLoudlyWhenTheAccountIsGone() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.currentUser(userId))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Account not found");
    }
}
