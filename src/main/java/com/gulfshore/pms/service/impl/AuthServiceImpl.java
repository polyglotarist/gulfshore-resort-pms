package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.GuestRequest;
import com.gulfshore.pms.dto.request.LoginRequest;
import com.gulfshore.pms.dto.request.RegisterRequest;
import com.gulfshore.pms.dto.response.LoginResponse;
import com.gulfshore.pms.entity.AppUser;
import com.gulfshore.pms.enums.Role;
import com.gulfshore.pms.exception.BusinessRuleException;
import com.gulfshore.pms.repository.GuestRepository;
import com.gulfshore.pms.repository.AppUserRepository;
import com.gulfshore.pms.security.TokenService;
import com.gulfshore.pms.service.AuthService;
import com.gulfshore.pms.service.GuestService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthServiceImpl implements AuthService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final GuestRepository guestRepository;
    private final GuestService guestService;

    @Override
    public LoginResponse login(LoginRequest request) {
        AppUser user = userRepository.findByEmail(normalise(request.email()))
                .filter(AppUser::isEnabled)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        log.info("User {} logged in", user.getId());
        return tokenService.issue(user);
    }

    @Override
    @Transactional
    public LoginResponse register(RegisterRequest request) {
        String email = normalise(request.email());
        // A guest record made by the front desk is never handed to whoever signs up with its email first:
        // without proving they own the address, that would show a stranger someone else's stays.
        if (userRepository.existsByEmail(email) || guestRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessRuleException("This email already has an account or a booking with us. "
                    + "Sign in, or ask the front desk to set up your login.");
        }
        guestService.create(new GuestRequest(request.firstName().trim(), request.lastName().trim(), email,
                request.phone(), null, null, false, null, null, null));
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.GUEST);
        userRepository.save(user);
        log.info("Guest account {} registered", user.getId());
        return tokenService.issue(user);
    }

    private static String normalise(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }
}
