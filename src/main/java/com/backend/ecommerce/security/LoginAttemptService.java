package com.backend.ecommerce.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.concurrent.*;

@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 3;
    private static final long BLOCK_DURATION = TimeUnit.MINUTES.toMillis(5);

    private final ConcurrentHashMap<String, LoginAttempt> attempts =
            new ConcurrentHashMap<>();

    public void checkBlocked(String email) {
        String key = normalizeEmail(email);
        LoginAttempt attempt = attempts.computeIfPresent(key, (k, value) ->
                value.blockedUntil() > 0 &&
                        System.currentTimeMillis() >= value.blockedUntil()
                        ? null : value);

        if (attempt != null && attempt.blockedUntil() > System.currentTimeMillis()) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed login attempts. Please try again after 5 minutes."
            );
        }
    }

    public void loginFailed(String email) {
        attempts.compute(normalizeEmail(email), (key, attempt) -> {
            long now = System.currentTimeMillis();

            if (attempt != null && attempt.blockedUntil() > now) {
                return attempt;
            }

            int count = attempt == null || attempt.blockedUntil() > 0
                    ? 1 : attempt.count() + 1;

            return new LoginAttempt(
                    count,
                    count >= MAX_ATTEMPTS ? now + BLOCK_DURATION : 0
            );
        });
    }

    public void loginSucceeded(String email) {
        attempts.remove(normalizeEmail(email));
    }

    private String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private record LoginAttempt(int count, long blockedUntil) {
    }
}