package com.inditex.sos.cuadretec.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.CuadreTecProperties;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class DataGravityClientTest {
    private HttpServer server;

    @AfterEach void stopServer() { if (server != null) server.stop(0); }

    @Test
    void startsInactiveAndDeactivateClearsToken() throws Exception {
        Scenario scenario = scenario(false);
        assertThatThrownBy(scenario.client::healthCount).hasMessageContaining("no está activo");
        scenario.client.activate();
        assertThat(scenario.client.healthCount()).isEqualTo(12_804);
        scenario.client.deactivate();
        scenario.client.activate();
        assertThat(scenario.client.healthCount()).isEqualTo(12_804);
        assertThat(scenario.tokens).hasValue(2);
    }

    @Test
    void healthUsesCountCachesTokenAndReauthenticatesExactlyOnceAfterUnauthorized() throws Exception {
        Scenario scenario = scenario(true);
        scenario.client.activate();
        assertThat(scenario.client.healthCount()).isEqualTo(12_804);
        assertThat(scenario.client.healthCount()).isEqualTo(12_804);
        assertThat(scenario.tokens).hasValue(2);
        assertThat(scenario.dataCalls).hasValue(3);
        assertThat(scenario.invalidBodies).hasValue(0);
    }

    @Test
    void explainsWhenAzureReceivesTheSecretIdInsteadOfTheSecretValue() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            requests.incrementAndGet();
            byte[] response = ("{\"error\":\"invalid_client\",\"error_description\":"
                    + "\"AADSTS7000215: Invalid client secret is provided.\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(401, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        CuadreTecProperties properties = new CuadreTecProperties();
        properties.setTokenUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/token");
        properties.setDataUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/data");
        properties.setRequestTimeout(Duration.ofSeconds(2));
        CuadreTecCredentialsProvider credentials = Mockito.mock(CuadreTecCredentialsProvider.class);
        when(credentials.get()).thenReturn(new CuadreTecCredentialsProvider.Credentials("id", "secret", "resource"));
        DataGravityClient client = new DataGravityClient(properties, credentials, new ObjectMapper());
        client.activate();

        assertThatThrownBy(client::healthCount)
                .hasMessage("Client secret inválido: configure el Value del secreto, no el Secret ID");
        assertThat(requests).hasValue(1);
    }

    @Test
    void downloadsTheDeclaredTotalInOneRequestFromNestedDataGravityResponse() throws Exception {
        AtomicInteger dataCalls = new AtomicInteger();
        AtomicReference<String> detailQuery = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            byte[] response = "{\"access_token\":\"token\",\"expires_in\":3600}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.createContext("/data", exchange -> {
            int call = dataCalls.incrementAndGet();
            String query = exchange.getRequestURI().getQuery();
            String responseBody;
            if (call == 1) {
                responseBody = "{\"data\":{\"data\":[{\"total\":2}]}}";
            } else {
                detailQuery.set(query);
                responseBody = "{\"data\":{\"data\":[{\"orderId\":\"1\"},{\"orderId\":\"2\"}]}}";
            }
            byte[] response = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        CuadreTecProperties properties = new CuadreTecProperties();
        properties.setTokenUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/token");
        properties.setDataUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/data");
        properties.setRequestTimeout(Duration.ofSeconds(2));
        CuadreTecCredentialsProvider credentials = Mockito.mock(CuadreTecCredentialsProvider.class);
        when(credentials.get()).thenReturn(new CuadreTecCredentialsProvider.Credentials("id", "secret", "resource"));
        DataGravityClient client = new DataGravityClient(properties, credentials, new ObjectMapper());
        client.activate();

        assertThat(client.download((rows, percent) -> { })).extracting(row -> row.orderId())
                .containsExactly("1", "2");
        assertThat(dataCalls).hasValue(2);
        assertThat(detailQuery).hasValue("limit=2");
    }

    private Scenario scenario(boolean unauthorizedFirst) throws Exception {
        AtomicInteger tokens = new AtomicInteger();
        AtomicInteger dataCalls = new AtomicInteger();
        AtomicInteger invalidBodies = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/token", exchange -> {
            tokens.incrementAndGet();
            byte[] response = "{\"access_token\":\"test-token\",\"expires_in\":3600}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.createContext("/data", exchange -> {
            int call = dataCalls.incrementAndGet();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (!"?limit=1".equals(exchange.getRequestURI().getQuery() == null ? "" : "?" + exchange.getRequestURI().getQuery())
                    || !body.contains("COUNT()")) invalidBodies.incrementAndGet();
            if (unauthorizedFirst && call == 1) {
                exchange.sendResponseHeaders(401, -1);
            } else {
                byte[] response = "{\"data\":[{\"total\":12804}]}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
            exchange.close();
        });
        server.start();
        CuadreTecProperties properties = new CuadreTecProperties();
        properties.setTokenUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/token");
        properties.setDataUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/data");
        properties.setRequestTimeout(Duration.ofSeconds(2));
        CuadreTecCredentialsProvider credentials = Mockito.mock(CuadreTecCredentialsProvider.class);
        when(credentials.get()).thenReturn(new CuadreTecCredentialsProvider.Credentials("id", "secret ", "resource"));
        return new Scenario(new DataGravityClient(properties, credentials, new ObjectMapper()), tokens, dataCalls, invalidBodies);
    }

    private record Scenario(DataGravityClient client, AtomicInteger tokens, AtomicInteger dataCalls,
            AtomicInteger invalidBodies) {}
}
