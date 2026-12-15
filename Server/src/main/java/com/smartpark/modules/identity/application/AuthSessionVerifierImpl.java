package com.smartpark.modules.identity.application;

import com.smartpark.common.security.AuthSessionVerifier;
import com.smartpark.modules.identity.infrastructure.AuthSessionRepository;
import com.smartpark.modules.identity.infrastructure.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Service
public class AuthSessionVerifierImpl implements AuthSessionVerifier {

    private final AuthSessionRepository authSessionRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public AuthSessionVerifierImpl(AuthSessionRepository authSessionRepository,
                                   UserRepository userRepository,
                                   Clock clock) {
        this.authSessionRepository = authSessionRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSessionActive(UUID authSessionId) {
        if (authSessionId == null) {
            return false;
        }
        return authSessionRepository.findById(authSessionId)
                .filter(session -> session.isActiveAt(clock.instant()))
                .flatMap(session -> userRepository.findById(session.getUserId()))
                .map(user -> "ACTIVE".equals(user.getStatus()))
                .orElse(false);
    }
}
