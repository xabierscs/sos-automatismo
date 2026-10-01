package com.inditex.sos.aftersales;

import java.time.Instant;

public record AftersalesSession(
        String openAmToken,
        String sessionCookie,
        Instant createdAt,
        Instant expiresAt) {

    public AftersalesSession {
        if (openAmToken == null || openAmToken.isBlank()
                || sessionCookie == null || sessionCookie.isBlank()) {
            throw new IllegalArgumentException("La sesion requiere token OpenAM y cookie Aftersales");
        }
    }

    public boolean isValidAt(Instant instant) {
        return instant.isBefore(expiresAt);
    }

    @Override
    public String toString() {
        return "AftersalesSession[openAmToken=***, sessionCookie=session=***, createdAt="
                + createdAt + ", expiresAt=" + expiresAt + "]";
    }
}
