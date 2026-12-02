
package tech.kood.marquee;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import tech.kood.marquee.http.RouterHandler;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

class RouterHandlerErrorTest {

    @Test
    void unexpectedExceptionReturnsGenericErrorAndIsLogged()
            throws Exception {

        String technicalMessage =
                "Sensitive internal database failure";

        AtomicReference<LogRecord> capturedLog =
                new AtomicReference<>();

        Logger logger = Logger.getLogger(
                RouterHandler.class.getName());

        Handler testLogHandler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel().intValue()
                        >= Level.SEVERE.intValue()) {
                    capturedLog.set(record);
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };

        testLogHandler.setLevel(Level.ALL);
        logger.addHandler(testLogHandler);

        HttpServer server = HttpServer.create(
                new InetSocketAddress(0), 0);

        try {
            RouterHandler router = new RouterHandler(
                    (exchange, id) -> {
                        throw new IllegalStateException(
                                technicalMessage);
                    },
                    (exchange, id) -> {
                    },
                    (exchange, id) -> {
                    });

            server.createContext("/", router);
            server.start();

            int port = server.getAddress().getPort();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://localhost:" + port + "/films"))
                    .GET()
                    .build();

            HttpResponse<String> response =
                    HttpClient.newHttpClient().send(
                            request,
                            HttpResponse.BodyHandlers.ofString());

            // The client must receive HTTP 500.
            assertEquals(500, response.statusCode());

            // Verify the existing JSON error envelope.
            JsonObject body = JsonParser.parseString(response.body())
                    .getAsJsonObject();

            JsonObject error = body.getAsJsonObject("error");

            assertEquals(500, error.get("code").getAsInt());
            assertEquals(
                    "Internal server error",
                    error.get("message").getAsString());

            // Internal technical details must not reach the client.
            assertFalse(response.body().contains(technicalMessage));
            assertFalse(response.body().contains("IllegalStateException"));

            // The server must record the technical exception.
            LogRecord log = capturedLog.get();

            assertNotNull(log, "The unexpected error should be logged");
            assertEquals(Level.SEVERE, log.getLevel());
            assertNotNull(log.getThrown());
            assertEquals(
                    technicalMessage,
                    log.getThrown().getMessage());

        } finally {
            server.stop(0);
            logger.removeHandler(testLogHandler);
        }
    }
}
