package com.smartrecruitassistant.service;

import com.smartrecruitassistant.dto.LoginRequest;
import com.smartrecruitassistant.dto.LoginResponse;
import com.smartrecruitassistant.entity.UserAccount;
import com.smartrecruitassistant.exception.ApiException;
import com.smartrecruitassistant.repository.UserAccountRepository;
import com.smartrecruitassistant.security.CurrentUserService;
import com.smartrecruitassistant.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CurrentUserService currentUserService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            CurrentUserService currentUserService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.currentUserService = currentUserService;
    }

    public LoginResponse login(LoginRequest request) {
        UserAccount user = userAccountRepository.findByEmailIgnoreCase(request.email())
                .filter(UserAccount::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return toResponse(user, jwtService.createToken(user));
    }

    public LoginResponse me() {
        return toResponse(currentUserService.requireCurrentUser(), null);
    }

    private LoginResponse toResponse(UserAccount user, String token) {
        return new LoginResponse(token, user.getId(), user.getFullName(), user.getEmail(), user.getRole());
    }
}
