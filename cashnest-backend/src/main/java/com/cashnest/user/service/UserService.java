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

    /**
     * 회원을 만들고 가입 이벤트를 발행한다. 로컬 테스트 계정 생성에도 쓴다.
     *
     * @param email 앞뒤 공백을 지우고 소문자로 바꾼 이메일
     * @throws ApplicationException {@code USER_EMAIL_DUPLICATED}: 이미 가입된 이메일일 때(동시 가입으로 유일 제약을 위반한 경우 포함)
     */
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

    /**
     * 로그인한 회원의 정보를 조회한다.
     *
     * @throws AuthException {@code UNAUTHORIZED}: 토큰은 유효하지만 회원이 이미 삭제됐을 때
     */
    public UserResponse getMe(Long userId) {
        return userRepository.findById(userId)
                .map(UserResponse::from)
                .orElseThrow(() -> new AuthException(SystemExceptionCode.UNAUTHORIZED));
    }
}
