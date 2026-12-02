
package tech.kood.marquee.http;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.PrintStream;
import java.time.Instant;
import java.util.Objects;

public final class LoggingHandler implements HttpHandler {

    private final HttpHandler delegate;
    private final PrintStream output;

    public LoggingHandler(HttpHandler delegate) {
        this(delegate, System.out);
    }

    // Allows tests to capture log output without changing System.out.
    public LoggingHandler(HttpHandler delegate, PrintStream output) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        long startTime = System.nanoTime();

        try {
            delegate.handle(exchange);
        } finally {
            long durationMs =
                    (System.nanoTime() - startTime) / 1_000_000;

            int status = exchange.getResponseCode();

            if (status < 0) {
                status = 500;
            }

            JsonObject logEntry = new JsonObject();
            logEntry.addProperty("ts", Instant.now().toString());
            logEntry.addProperty("method", exchange.getRequestMethod());
            logEntry.addProperty("path", exchange.getRequestURI().getPath());
            logEntry.addProperty("status", status);
            logEntry.addProperty("duration_ms", durationMs);

            output.println(logEntry.toString());
        }
    }
}
