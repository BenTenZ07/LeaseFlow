
package server;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import manager.IPPoolManager;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class MonitoringServer {

    public static void start(IPPoolManager pool) {

        try {

            HttpServer httpServer = HttpServer.create(
                new InetSocketAddress(8081), 0
            );

            // Endpoint 1: Pool statistics
            httpServer.createContext("/api/status", exchange -> {

                if (!exchange.getRequestMethod().equals("GET")) {
                    sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                    return;
                }

                String response = pool.getStatusJson();

                sendResponse(exchange, 200, response);
            });

            // Endpoint 2: Active leases
            httpServer.createContext("/api/leases", exchange -> {

                if (!exchange.getRequestMethod().equals("GET")) {
                    sendResponse(exchange, 405, "{\"error\":\"Method not allowed\"}");
                    return;
                }

                String response = pool.getLeasesJson();

                sendResponse(exchange, 200, response);
            });

            httpServer.setExecutor(null);
            httpServer.start();

            System.out.println("Monitoring API started!");
            System.out.println("Listening on port: 8081");

        } catch (IOException e) {

            System.out.println(
                "Monitoring API error: " + e.getMessage()
            );
        }
    }

    private static void sendResponse(
        HttpExchange exchange,
        int statusCode,
        String response
    ) throws IOException {

        byte[] responseBytes =
            response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
            "Content-Type", "application/json; charset=UTF-8"
        );

        exchange.getResponseHeaders().set(
            "Access-Control-Allow-Origin", "*"
        );

        exchange.sendResponseHeaders(
            statusCode, responseBytes.length
        );

        try (OutputStream output =
                 exchange.getResponseBody()) {

            output.write(responseBytes);
        }
    }
}
