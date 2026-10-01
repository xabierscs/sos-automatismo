package com.inditex.sos.aftersales;

import com.inditex.sos.config.AftersalesProperties;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Service;

@Service
public class AftersalesSessionService {
    private final AftersalesProperties properties;
    private final OpenAmLoginClient loginClient;
    private final AftersalesCredentialsProvider credentialsProvider;
    private final ReentrantLock loginLock = new ReentrantLock();
    private volatile AftersalesSession session;

    public AftersalesSessionService(AftersalesProperties properties, OpenAmLoginClient loginClient,
            AftersalesCredentialsProvider credentialsProvider) {
        this.properties = properties;
        this.loginClient = loginClient;
        this.credentialsProvider = credentialsProvider;
    }

    public boolean isEnabled() { return properties.isEnabled(); }

    public boolean hasCredentials() { return credentialsProvider.find().isPresent(); }

    public AftersalesSession ensureSession() {
        AftersalesSession current = session;
        if (current != null && current.isValidAt(Instant.now())) return current;
        loginLock.lock();
        try {
            current = session;
            if (current != null && current.isValidAt(Instant.now())) return current;
            session = loginClient.login();
            return session;
        } finally {
            loginLock.unlock();
        }
    }

    public Optional<AftersalesSession> currentSession() {
        AftersalesSession current = session;
        return current != null && current.isValidAt(Instant.now())
                ? Optional.of(current) : Optional.empty();
    }

    public void invalidate() {
        loginLock.lock();
        try {
            session = null;
        } finally {
            loginLock.unlock();
        }
    }
}
