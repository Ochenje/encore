package tech.kood.marquee.http;

import com.sun.net.httpserver.HttpExchange;
import java.util.List;

public final class ContentNegotiation {

    public enum Format {
        JSON,
        HTML
    }

    private ContentNegotiation() {
    }

    public static Format resolveFormat(HttpExchange exchange) {
        List<String> acceptHeaders = exchange.getRequestHeaders().get("Accept");
        if (acceptHeaders == null || acceptHeaders.isEmpty()) {
            return Format.JSON;
        }
        String joined = String.join(",", acceptHeaders).toLowerCase();
        int htmlIndex = joined.indexOf("text/html");
        int jsonIndex = joined.indexOf("application/json");

        if (htmlIndex >= 0 && (jsonIndex < 0 || htmlIndex < jsonIndex)) {
            return Format.HTML;
        }
        return Format.JSON;
    }
}
