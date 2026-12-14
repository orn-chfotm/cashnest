package com.cashnest.user.service;

import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.global.error.exception.AuthException;
import com.cashnest.global.error.code.SystemExceptionCode;
import com.cashnest.user.code.UserExceptionCode;
import com.cashnest.user.domain.User;
import com.cashnest.user.domain.UserRegisteredEvent;
import com.cashnest.user.dto.UserResponse;
import com.cashnest.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       ApplicationEventPublisher eventPublisher) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.eventPublisher = eventPublisher;
    }

    /** Registers a user. The e-mail must already be normalized. Also used by the local test account. */
    @Transactional
    public UserResponse register(String email, String rawPassword) {
        if (userRepository.existsByEmail(email)) {
            throw new ApplicationException(UserExceptionCode.EMAIL_DUPLICATED);
        }
        User saved;
        try {
            saved = userRepository.saveAndFlush(User.create(email, passwordEncoder.encode(rawPassword)));
        } catch (DataIntegrityViolationException e) {
            // concurrent signup with the same e-mail hit uk_users_email
            throw new ApplicationException(UserExceptionCode.EMAIL_DUPLICATED, e);
        }
        eventPublisher.publishEvent(new UserRegisteredEvent(saved.getId()));
        return UserResponse.from(saved);
    }

    public UserResponse getMe(Long userId) {
        return userRepository.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new AuthException(SystemExceptionCode.UNAUTHORIZED));
    }
}
