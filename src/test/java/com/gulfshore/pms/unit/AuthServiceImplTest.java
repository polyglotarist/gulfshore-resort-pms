package com.gulfshore.pms.unit;

import com.gulfshore.pms.dto.request.LoginRequest;
import com.gulfshore.pms.dto.request.RegisterRequest;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.service.GuestService;
import org.mockito.ArgumentCaptor;
import com.gulfshore.pms.dto.response.LoginResponse;
import com.gulfshore.pms.entity.AppUser;
import com.gulfshore.pms.enums.Role;
import com.gulfshore.pms.repository.AppUserRepository;
import com.gulfshore.pms.security.TokenService;
import com.gulfshore.pms.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock AppUserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock TokenService tokenService;
    @Mock GuestRepository guestRepository;
    @Mock GuestService guestService;
    @InjectMocks AuthServiceImpl authService;

    @Test
    void login_withCorrectPassword_returnsToken() {
        AppUser user = user("hash");
        user.setRole(Role.MANAGER);
        when(userRepository.findByEmail("manager@gulfshore.test")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Admin123!", "hash")).thenReturn(true);
        when(tokenService.issue(user)).thenReturn(new LoginResponse("jwt", "Bearer", 7200));

        LoginResponse response = authService.login(new LoginRequest("manager@gulfshore.test", "Admin123!"));

        assertThat(response.accessToken()).isEqualTo("jwt");
    }

    @Test
    void login_withWrongPassword_throwsBadCredentials() {
        when(userRepository.findByEmail("manager@gulfshore.test")).thenReturn(Optional.of(user("hash")));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("manager@gulfshore.test", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void login_withUnknownEmail_throwsBadCredentials() {
        when(userRepository.findByEmail("nobody@gulfshore.test")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@gulfshore.test", "x")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void login_withDisabledUser_throwsBadCredentials() {
        AppUser user = user("hash");
        user.setEnabled(false);
        when(userRepository.findByEmail("manager@gulfshore.test")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("manager@gulfshore.test", "Admin123!")))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(passwordEncoder, tokenService);
    }

    private static AppUser user(String passwordHash) {
        AppUser user = new AppUser();
        user.setEmail("manager@gulfshore.test");
        user.setPasswordHash(passwordHash);
        return user;
    }

    @Test
    void register_createsAGuestRecordAndAGuestLogin_andSignsIn() {
        LoginResponse token = new LoginResponse("jwt", "Bearer", 3600);
        when(passwordEncoder.encode("Sunset2026!")).thenReturn("hash");
        when(tokenService.issue(any())).thenReturn(token);

        LoginResponse response = authService.register(new RegisterRequest(" Amelia ", "Hart", " Amelia.Hart@Example.com ", "Sunset2026!", null));

        assertThat(response).isEqualTo(token);
        ArgumentCaptor<AppUser> user = ArgumentCaptor.forClass(AppUser.class);
        verify(userRepository).save(user.capture());
        assertThat(user.getValue().getEmail()).isEqualTo("amelia.hart@example.com");
        assertThat(user.getValue().getRole()).isEqualTo(Role.GUEST);
        assertThat(user.getValue().getPasswordHash()).isEqualTo("hash");
        verify(guestService).create(org.mockito.ArgumentMatchers.argThat(g ->
                g.firstName().equals("Amelia") && g.email().equals("amelia.hart@example.com")));
    }

    @Test
    void register_withAnEmailTheHotelAlreadyKnows_isRefused() {
        when(guestRepository.existsByEmailIgnoreCase("amelia.hart@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("A", "H", "amelia.hart@example.com", "Sunset2026!", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("ask the front desk");
        verify(userRepository, never()).save(any());
        verifyNoInteractions(guestService);
    }

    @Test
    void login_ignoresCaseAndSpacesInTheEmail() {
        when(userRepository.findByEmail("manager@gulfshore.test")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest(" Manager@Gulfshore.test ", "x")))
                .isInstanceOf(BadCredentialsException.class);
    }
}
