package com.redix.redixdb.http;

import com.redix.redixdb.command.CommandRegistry;
import com.redix.redixdb.storage.InMemoryDataStore;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HttpGatewayTest {

    @Test
    void parsesQuotedArguments() {
        assertEquals(
                List.of("SET", "greeting", "hello world"),
                HttpGateway.parseCommandLine("SET greeting \"hello world\""));
    }

    @Test
    void servesHealthAndSafeCommandsOnly() throws Exception {
        CommandRegistry registry = CommandRegistry.createDefault(new InMemoryDataStore());
        try (HttpGateway gateway = new HttpGateway(registry, 0)) {
            gateway.start();
            HttpClient client = HttpClient.newHttpClient();
            String base = "http://127.0.0.1:" + gateway.port();

            HttpResponse<String> health = client.send(
                    HttpRequest.newBuilder(URI.create(base + "/health")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, health.statusCode());
            assertTrue(health.body().contains("\"status\":\"ok\""));

            HttpResponse<String> set = post(client, base, "SET name Ankit");
            assertEquals(200, set.statusCode());
            assertEquals("OK", set.body());

            HttpResponse<String> get = post(client, base, "GET name");
            assertEquals(200, get.statusCode());
            assertEquals("Ankit", get.body());

            HttpResponse<String> blocked = post(client, base, "CONFIG SET maxmemory 0");
            assertEquals(403, blocked.statusCode());
            assertTrue(blocked.body().contains("not allowed"));
        }
    }

    private static HttpResponse<String> post(HttpClient client, String base, String command)
            throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create(base + "/api/command"))
                        .POST(HttpRequest.BodyPublishers.ofString(command))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
