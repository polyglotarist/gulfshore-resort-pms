package com.gulfshore.pms.service.impl;

import com.gulfshore.pms.dto.request.LoginRequest;
import com.gulfshore.pms.dto.response.LoginResponse;
import com.gulfshore.pms.entity.AppUser;
import com.gulfshore.pms.repository.AppUserRepository;
import com.gulfshore.pms.security.TokenService;
import com.gulfshore.pms.service.AuthService;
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

    @Override
    public LoginResponse login(LoginRequest request) {
        AppUser user = userRepository.findByEmail(request.email())
                .filter(AppUser::isEnabled)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        log.info("User {} logged in", user.getId());
        return tokenService.issue(user);
    }
}