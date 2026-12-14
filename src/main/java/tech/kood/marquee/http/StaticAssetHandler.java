package tech.kood.marquee.http;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.InputStream;

public final class StaticAssetHandler {

    private StaticAssetHandler() {
    }

    public static void handle(HttpExchange exchange, String path) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(405, -1);
            exchange.close();
            return;
        }
        String resourcePath = path.startsWith("/") ? path.substring(1) : path;
        if (resourcePath.contains("..")) {
            exchange.sendResponseHeaders(400, -1);
            exchange.close();
            return;
        }
        try (InputStream in = StaticAssetHandler.class.getClassLoader().getResourceAsStream(resourcePath)) {
            if (in == null) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
            byte[] bytes = in.readAllBytes();
            String contentType = resourcePath.endsWith(".css")
                    ? "text/css; charset=utf-8"
                    : "application/octet-stream";
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        }
    }
}
