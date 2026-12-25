package com.vinsguru.netflux.user.service;

import com.vinsguru.netflux.user.dto.LoginRequest;
import com.vinsguru.netflux.user.dto.LoginResponse;
import com.vinsguru.netflux.user.dto.RegisterRequest;
import com.vinsguru.netflux.user.entity.User;
import com.vinsguru.netflux.user.exceptions.InvalidCredentialsException;
import com.vinsguru.netflux.user.exceptions.UsernameAlreadyExistsException;
import com.vinsguru.netflux.user.mapper.UserMapper;
import com.vinsguru.netflux.user.repository.UserRepository;
import com.vinsguru.netflux.user.util.BcryptUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional
    public void register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new UsernameAlreadyExistsException(request.username());
        }
        var user = UserMapper.toEntity(request, passwordEncoder.encode(request.password()));
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // another request registered the same username after the check above
            throw new UsernameAlreadyExistsException(request.username());
        }
    }

    public LoginResponse login(LoginRequest request) {
        return userRepository.findByUsername(request.username())
                .filter(user -> passwordMatches(request.password(), user))
                .map(user -> UserMapper.toLoginResponse(user, tokenService.createToken(user.getId())))
                .orElseThrow(InvalidCredentialsException::new);
    }

    private boolean passwordMatches(String password, User user) {
        return BcryptUtils.isWithinLimit(password) && passwordEncoder.matches(password, user.getPassword());
    }

}
