
package tech.kood.marquee;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tech.kood.marquee.http.LoggingHandler;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoggingHandlerTest {

    @Test
    void logsOneJsonEntryWithRequiredFieldsWithoutSensitiveData()
            throws Exception {

        ByteArrayOutputStream logOutput = new ByteArrayOutputStream();
        CountDownLatch logWritten = new CountDownLatch(1);

        PrintStream logStream = new PrintStream(
                logOutput, true, StandardCharsets.UTF_8) {
            @Override
            public void println(String value) {
                super.println(value);
                logWritten.countDown();
            }
        };

        HttpServer server = HttpServer.create(
                new InetSocketAddress(0), 0);

        server.createContext("/", new LoggingHandler(exchange -> {
            // Simulate a handler processing a request body.
            exchange.getRequestBody().readAllBytes();

            byte[] responseBody =
                    "created".getBytes(StandardCharsets.UTF_8);

            exchange.sendResponseHeaders(201, responseBody.length);

            try (OutputStream response = exchange.getResponseBody()) {
                response.write(responseBody);
            }
        }, logStream));

        server.start();

        try {
            int port = server.getAddress().getPort();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://localhost:" + port
                                    + "/films?token=query-secret"))
                    .header("Content-Type", "text/plain")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "body-secret"))
                    .build();

            HttpClient client = HttpClient.newHttpClient();

            HttpResponse<String> response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(201, response.statusCode());
            assertEquals("created", response.body());

            // Wait for the server thread to finish writing the log.
            assertTrue(
                    logWritten.await(5, TimeUnit.SECONDS),
                    "The request log should be written within five seconds");

            logStream.flush();

            String logs = logOutput.toString(StandardCharsets.UTF_8);

            // Exactly one log line must be written for the request.
            String[] lines = logs.strip().split("\\R");
            assertEquals(1, lines.length);

            JsonObject entry = JsonParser.parseString(lines[0])
                    .getAsJsonObject();

            // Verify all required JSON fields.
            assertTrue(entry.has("ts"));
            assertTrue(entry.has("method"));
            assertTrue(entry.has("path"));
            assertTrue(entry.has("status"));
            assertTrue(entry.has("duration_ms"));

            // Verify the timestamp is valid ISO-8601.
            Instant.parse(entry.get("ts").getAsString());

            assertEquals("POST", entry.get("method").getAsString());
            assertEquals("/films", entry.get("path").getAsString());
            assertEquals(201, entry.get("status").getAsInt());
            assertTrue(entry.get("duration_ms").getAsLong() >= 0);

            // Query parameters and request bodies must not be logged.
            assertFalse(logs.contains("query-secret"));
            assertFalse(logs.contains("body-secret"));
            assertFalse(logs.contains("token="));

        } finally {
            server.stop(0);
            logStream.close();
        }
    }
}
