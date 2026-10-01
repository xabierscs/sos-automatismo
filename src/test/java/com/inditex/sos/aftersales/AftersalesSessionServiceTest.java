package com.inditex.sos.aftersales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.inditex.sos.config.AftersalesProperties;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AftersalesSessionServiceTest {
    @Test
    void cachesBothOpenAmTokenAndNormalizedSessionCookie() {
        AftersalesProperties properties = new AftersalesProperties();
        properties.setUsername("user");
        properties.setPassword("password");
        OpenAmLoginClient client = mock(OpenAmLoginClient.class);
        AftersalesCredentialsProvider credentialsProvider = mock(AftersalesCredentialsProvider.class);
        when(credentialsProvider.find()).thenReturn(java.util.Optional.of(
                new AftersalesCredentialsProvider.Credentials("user", "password")));
        AftersalesSession expected = new AftersalesSession(
                "openam-token", "session=app-cookie", Instant.now(), Instant.now().plusSeconds(300));
        when(client.login()).thenReturn(expected);
        AftersalesSessionService service = new AftersalesSessionService(
                properties, client, credentialsProvider);

        AftersalesSession first = service.ensureSession();
        AftersalesSession second = service.ensureSession();

        assertThat(first.openAmToken()).isEqualTo("openam-token");
        assertThat(first.sessionCookie()).isEqualTo("session=app-cookie");
        assertThat(second).isSameAs(first);
        verify(client, times(1)).login();
    }

    @Test
    void invalidationRemovesBothValuesFromMemory() {
        AftersalesProperties properties = new AftersalesProperties();
        OpenAmLoginClient client = mock(OpenAmLoginClient.class);
        AftersalesCredentialsProvider credentialsProvider = mock(AftersalesCredentialsProvider.class);
        AftersalesSessionService service = new AftersalesSessionService(
                properties, client, credentialsProvider);

        service.invalidate();

        assertThat(service.currentSession()).isEmpty();
    }
}
