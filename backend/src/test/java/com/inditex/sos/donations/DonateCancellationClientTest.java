package com.inditex.sos.donations;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.inditex.sos.config.DonateCancellationProperties;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DonateCancellationClientTest {
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void acceptsSuccessfulCancellationWithoutReadingItsBody() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/store/10701/donate/111200000007909/cancel", exchange -> {
            byte[] response = "Donation cancelled".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();

        DonateCancellationProperties properties = new DonateCancellationProperties();
        properties.setCancelUrl("http://127.0.0.1:" + server.getAddress().getPort()
                + "/store/{storeId}/donate/{order}/cancel");
        DonateCancellationClient client = new DonateCancellationClient(properties, new ObjectMapper());

        DonateCancellationClient.ApiResponse response = client.cancel(
                "111200000007909", "10701", "encoded-authorization");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body().isObject()).isTrue();
        assertThat(response.body().isEmpty()).isTrue();
    }
}
